package com.anchor.focus;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.InputStream;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** True OpenGL ES 2.0 animated 3D island. Offline and built from procedural geometry.
 * Rotation, pinch zoom and ray/ground picking work independently of screen size.
 */
final class LivingWorldView extends GLSurfaceView {
    interface LandTap { void onLandTap(float normalizedX,float normalizedY); }
    interface RenderError { void onRenderError(String message); }
    private RenderError errorListener;
    private final IslandRenderer world;
    private LandTap listener;
    private float oldX,oldY,oldPinch,downX,downY;
    private boolean dragging=false,multiTouch=false;
    private final int touchSlop;
    private final Handler frameHandler=new Handler(Looper.getMainLooper());
    private boolean viewportResumed=false,ambientFrames=true;
    // Capped redraws: 30 FPS is enough for slow fantasy vegetation and saves battery vs 60+ FPS.
    // Camera gestures can still call requestRender() immediately for responsiveness.
    private final Runnable nextFrame=new Runnable(){@Override public void run(){
        if(!viewportResumed||!ambientFrames)return;
        if(isShown())requestRender();
        frameHandler.postDelayed(this,isShown()?33L:250L);
    }};
    LivingWorldView(Context c,int biome,List<Integer> trees,List<float[]> positions,Set<String> owned,List<WorldGameStore.Placement> purchased){
        super(c);
        touchSlop=ViewConfiguration.get(c).getScaledTouchSlop();
        setEGLContextClientVersion(2);
        setEGLConfigChooser(8,8,8,8,16,0);
        setPreserveEGLContextOnPause(true);
        world=new IslandRenderer(biome,trees,positions,owned,convert(purchased), c.getAssets(),
            message->post(()->{if(errorListener!=null)errorListener.onRenderError(message);}));
        setRenderer(world);
        setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        setContentDescription("Living 3D island. Drag to orbit, pinch to zoom, tap land to plant earned seeds.");
    }
    /** New eight-realm campaign scene, separate from legacy island rendering. */
    LivingWorldView(Context c,int realm,int stage,int decorations){
        this(c,0,java.util.Collections.<Integer>emptyList(),
            java.util.Collections.<float[]>emptyList(),java.util.Collections.<String>emptySet(),
            java.util.Collections.<WorldGameStore.Placement>emptyList());
        world.realmMode=true;world.realmIndex=realm;world.realmStage=stage;world.realmDecorations=decorations;
        world.distance=stage>=7?19.0f:10.7f;
        world.elevation=.52f;
        setContentDescription("Animated 3D fantasy realm. Drag to orbit and pinch to zoom.");
    }
    void updateRealm(int realm,int stage,int decorations){
        queueEvent(()->{world.realmMode=true;world.realmIndex=realm;world.realmStage=stage;
            world.realmDecorations=decorations;world.dirty=true;
            world.distance=stage>=7?19.0f:10.7f;});
        requestRender();
    }
    void setLandTap(LandTap cb){listener=cb;}
    void setRenderErrorListener(RenderError cb){errorListener=cb;}
    static List<IslandMesh.WorldSceneObject> convert(List<WorldGameStore.Placement> source){
        List<IslandMesh.WorldSceneObject> copy=new ArrayList<>();
        for(WorldGameStore.Placement p:source)copy.add(new IslandMesh.WorldSceneObject(p.id,p.x,p.y));
        return copy;
    }
    void update(int biome,List<Integer> trees,List<float[]> positions,Set<String> owned,List<WorldGameStore.Placement> purchased,boolean newPurchase){
        final ArrayList<Integer> t=new ArrayList<>(trees);
        final ArrayList<float[]> p=new ArrayList<>();for(float[] s:positions)p.add(s.clone());
        final Set<String> ownedCopy=new HashSet<>(owned);
        final List<IslandMesh.WorldSceneObject> bought=convert(purchased);
        queueEvent(()->world.updateData(biome,t,p,ownedCopy,bought,newPurchase));
        requestRender();
    }
    void resetCamera(){world.azimuth=0.66f;world.elevation=.52f;
        world.distance=world.realmMode&&world.realmStage<7?10.7f:19.0f;requestRender();}
    void toggleEvening(){world.night=!world.night;requestRender();}
    void reduceMotion(boolean reduced){
        world.reducedMotion=reduced;
        ambientFrames=!reduced;
        frameHandler.removeCallbacks(nextFrame);
        if(viewportResumed&&ambientFrames)frameHandler.post(nextFrame);
        requestRender();
    }
    @Override public void onResume(){
        super.onResume();viewportResumed=true;
        frameHandler.removeCallbacks(nextFrame);
        if(ambientFrames)frameHandler.post(nextFrame);
        requestRender();
    }
    @Override public void onPause(){
        viewportResumed=false;frameHandler.removeCallbacks(nextFrame);
        super.onPause();
    }
    @Override protected void onDetachedFromWindow(){
        viewportResumed=false;frameHandler.removeCallbacks(nextFrame);
        super.onDetachedFromWindow();
    }
    boolean isEvening(){return world.night;}
    @Override public boolean performClick(){super.performClick();return true;}
    @Override public boolean onTouchEvent(MotionEvent e){
        float x=e.getX(),y=e.getY();
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                downX=oldX=x;downY=oldY=y;dragging=false;multiTouch=false;return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                multiTouch=true;dragging=true;
                if(e.getPointerCount()>=2)oldPinch=distance(e);return true;
            case MotionEvent.ACTION_MOVE:
                if(e.getPointerCount()>1){
                    float pinch=distance(e);
                    if(oldPinch>1f){world.distance=IslandMesh.clamp(world.distance*oldPinch/Math.max(1,pinch),6.8f,23.0f);world.lastCameraInput=SystemClock.uptimeMillis();}
                    oldPinch=pinch;dragging=true;requestRender();
                } else {
                    if(Math.abs(x-downX)+Math.abs(y-downY)>touchSlop)dragging=true;
                    if(dragging){
                        world.azimuth+=(x-oldX)*.0105f;
                        world.lastCameraInput=SystemClock.uptimeMillis();
                        world.elevation=IslandMesh.clamp(world.elevation+(y-oldY)*.0065f,.34f,1.26f);
                        requestRender();
                    }
                    oldX=x;oldY=y;
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                multiTouch=true;oldPinch=0;oldX=x;oldY=y;return true;
            case MotionEvent.ACTION_UP:
                if(!dragging&&!multiTouch&&listener!=null){
                    float[] xy=world.pick(x,y,getWidth(),getHeight());
                    if(xy!=null){listener.onLandTap(xy[0],xy[1]);performClick();}
                }
                return true;
            case MotionEvent.ACTION_CANCEL:return true;
            default:return true;
        }
    }
    private float distance(MotionEvent e){
        float dx=e.getX(0)-e.getX(1),dy=e.getY(0)-e.getY(1);
        return (float)Math.hypot(dx,dy);
    }

    private static final class IslandRenderer implements GLSurfaceView.Renderer {
        private static final String VERTEX=
            "uniform mat4 uMvp;\n"+
            "uniform float uTime;\n"+
            "uniform float uBirth;\n"+
            "uniform vec2 uPlantXZ;\n"+
            "attribute vec3 aPosition;\n"+
            "attribute vec3 aColor;\n"+
            "attribute vec3 aNormal;\n"+
            "attribute float aMotion;\n"+
            "attribute float aMaterial;\n"+
            "varying vec3 vColor;\n"+
            "varying vec3 vWorld;\n"+
            "varying vec3 vNormal;\n"+
            "varying float vMotion;\n"+
            "varying float vMaterial;\n"+
            "void main(){\n"+
            " vec3 pos=aPosition;\n"+
            " if(aMotion>5.5){pos.y+=sin(uTime*1.8+pos.x*4.0+pos.z)*0.016;}\n"+
            " else if(aMotion>4.5){pos.x+=sin(uTime*0.43)*0.28;pos.z+=cos(uTime*0.43)*0.16;pos.y+=abs(sin(uTime*4.0))*0.028;}\n"+
            " else if(aMotion>3.5){float f=clamp((uTime-uBirth)/1.6,0.02,1.0);f=f*f*(3.0-2.0*f);pos.x=uPlantXZ.x+(pos.x-uPlantXZ.x)*f;pos.z=uPlantXZ.y+(pos.z-uPlantXZ.y)*f;pos.y=0.17+(pos.y-0.17)*f;}\n"+
            " else if(aMotion>2.5){pos.x+=sin(uTime*0.9+pos.z*2.0)*0.14;pos.y+=sin(uTime*2.7+pos.x*3.0)*0.12;}\n"+
            " else if(aMotion>0.5){float w=sin(uTime*1.04+pos.x*0.9+pos.z*1.2);pos.x+=w*0.033;pos.z+=w*0.023;}\n"+
            " else if(aMotion< -0.5){float wave=uTime*1.45+pos.x*5.0+pos.z*3.4;pos.y+=sin(wave)*0.018+cos(wave*.72)*0.013;pos.x+=cos(uTime*0.55+pos.z*3.0)*0.008;}\n"+
            " vColor=aColor;\n"+
            " vWorld=pos;\n"+
            " vNormal=normalize(aNormal);\n"+
            " vMotion=aMotion;\n"+
            " vMaterial=aMaterial;\n"+
            " gl_Position=uMvp*vec4(pos,1.0);\n"+
            "}";
        private static final String FRAGMENT=
            "precision mediump float;\n"+
            "uniform sampler2D uAtlas;\n"+
            "uniform float uHasAtlas;\n"+
            "uniform float uTime;\n"+
            "uniform float uNight;\n"+
            "uniform vec3 uCamera;\n"+
            "varying vec3 vColor;\n"+
            "varying vec3 vWorld;\n"+
            "varying vec3 vNormal;\n"+
            "varying float vMotion;\n"+
            "varying float vMaterial;\n"+
            "float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}\n"+
            "void main(){\n"+
            " vec3 n=normalize(vNormal);\n"+
            " float material=floor(vMaterial+0.5);\n"+
            " vec2 texCoords=abs(n.y)>.63?vWorld.xz:(abs(n.z)>abs(n.x)?vWorld.xy:vWorld.zy);\n"+
            " float scale=(material==3.0?6.4:(material==4.0||material==13.0?9.2:(material==6.0?2.6:4.9)));\n"+
            " vec2 local=fract(texCoords*scale);\n"+
            " vec2 cell=vec2(mod(material,4.0),floor(material/4.0));\n"+
            " vec2 atlas=(cell+vec2(.012)+local*.976)/4.0;\n"+
            " vec3 tex=texture2D(uAtlas,atlas).rgb;\n"+
            " vec3 base=mix(vColor,vColor*(.59+tex*.87),uHasAtlas*.89);\n"+
            " // Fine-scale break-up removes large uniform pastel polygons.\n"+
            " float grain=hash(floor(vWorld.xz*76.0+vWorld.y*19.0));\n"+
            " base*=.970+grain*.058;\n"+
            " vec3 sun=normalize(vec3(.55,.86,.36));\n"+
            " float diffuse=max(dot(n,sun),0.0);\n"+
            " float bounce=.23+.31*max(-n.y,0.0);\n"+
            " float ambient=.38+.22*max(n.y,0.0)+bounce*.13;\n"+
            " vec3 light=vec3(1.04,.955,.82)*(.20+.78*diffuse)+vec3(.29,.40,.54)*ambient;\n"+
            " vec3 viewDir=normalize(uCamera-vWorld);\n"+
            " float rim=pow(1.0-max(dot(n,viewDir),0.0),3.0);\n"+
            " float spec=max(dot(reflect(-sun,n),viewDir),0.0);\n"+
            " float isWater=1.0-step(.5,abs(material-7.0));\n"+
            " float metal=1.0-step(.5,abs(material-10.0));\n"+
            " float glass=1.0-step(.5,abs(material-11.0));\n"+
            " float highlight=pow(spec,20.0)*(isWater*.62+metal*.33+glass*.25+.035);\n"+
            " vec3 finalColor=base*light;\n"+
            " finalColor+=vec3(1.0,.86,.66)*highlight;\n"+
            " if(isWater>.5){\n"+
            "   float wave=sin(vWorld.x*19.0+uTime*1.5+sin(vWorld.z*12.0+uTime*1.1))*sin(vWorld.z*11.0-uTime*.8);\n"+
            "   finalColor+=vec3(.08,.23,.28)*(.5+.5*wave);\n"+
            "   finalColor+=rim*vec3(.13,.20,.22);\n"+
            " }\n"+
            " if(glass>.5){finalColor+=vec3(.19,.25,.21)*(.70+.30*sin(uTime*2.0+vWorld.y*3.0));}\n"+
            " if(metal>.5){finalColor+=rim*vec3(.16,.12,.06);}\n"+
            " // Natural filmic contrast, sun-warmed highlights and cooler distant haze.\n"+
            " float dist=length(uCamera-vWorld);\n"+
            " float fog=clamp((dist-8.0)/30.0,0.0,.38);\n"+
            " vec3 haze=mix(vec3(.52,.66,.70),vec3(.13,.19,.31),uNight);\n"+
            " finalColor=mix(finalColor,haze,fog);\n"+
            " finalColor=mix(finalColor,finalColor*vec3(.49,.64,.91),uNight*.72);\n"+
            " finalColor=max(finalColor,vec3(0.0));\n"+
            " finalColor=finalColor/(finalColor+vec3(.31));\n"+
            " finalColor=pow(finalColor,vec3(.99));\n"+
            " gl_FragColor=vec4(clamp(finalColor,0.0,1.0),1.0);\n"+
            "}";
        private static final String SKY_VERTEX="attribute vec2 aPosition; varying vec2 uv; void main(){uv=aPosition;gl_Position=vec4(aPosition,0.9999,1.0);}";
        private static final String SKY_FRAGMENT=
            "precision mediump float;\n"+
            "uniform float uNight;\n"+
            "uniform float uTime;\n"+
            "uniform float uRealm;\n"+
            "varying vec2 uv;\n"+
            "float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}\n"+
            "float noise(vec2 p){\n"+
            " vec2 i=floor(p),f=fract(p);f=f*f*(3.0-2.0*f);\n"+
            " float a=hash(i),b=hash(i+vec2(1.0,0.0)),c=hash(i+vec2(0.0,1.0)),d=hash(i+vec2(1.0,1.0));\n"+
            " return mix(mix(a,b,f.x),mix(c,d,f.x),f.y);\n"+
            "}\n"+
            "float fbm(vec2 p){float s=0.0,a=.52;for(int i=0;i<4;i++){s+=noise(p)*a;p=p*2.02+vec2(14.2,5.8);a*=.5;}return s;}\n"+
            "void main(){\n"+
            " float h=clamp((uv.y+1.0)*.5,0.0,1.0);\n"+
            " float sunset=1.0-step(.5,abs(uRealm-1.0));\n"+
            " vec3 zenith=mix(vec3(.19,.38,.56),vec3(.025,.045,.11),uNight);\n"+
            " vec3 horizon=mix(vec3(.71,.76,.75),vec3(.095,.12,.24),uNight);\n"+
            " horizon=mix(horizon,vec3(.90,.45,.22),sunset*(1.0-uNight)*.73);\n"+
            " vec3 col=mix(horizon,zenith,pow(h,.68));\n"+
            " vec2 sun=uv-vec2(-.65,.38);\n"+
            " float d=length(sun);\n"+
            " col+=vec3(1.0,.71,.40)*exp(-d*d*12.0)*(.26*(1.0-uNight));\n"+
            " col+=vec3(.95,.81,.56)*(1.0-smoothstep(.075,.092,d))*(1.0-uNight)*.72;\n"+
            " vec2 cloudUV=vec2(uv.x*2.25,uv.y*2.85)+vec2(uTime*.009,uTime*.002);\n"+
            " float cloud=fbm(cloudUV*2.1+fbm(cloudUV)*2.9);\n"+
            " float cloudBand=smoothstep(.42,.65,cloud)*smoothstep(-.3,.25,uv.y)*(.95-smoothstep(.65,.99,uv.y));\n"+
            " col=mix(col,mix(vec3(.95,.95,.92),vec3(.13,.17,.31),uNight),cloudBand*.48);\n"+
            " vec2 stars=floor((uv+1.0)*vec2(135.0,80.0));\n"+
            " float sparkle=step(.997,hash(stars))*(.7+.3*sin(uTime*.5+hash(stars)*6.28));\n"+
            " col+=uNight*vec3(.44,.58,.80)*sparkle;\n"+
            " float mist=exp(-pow((h-.18)*8.0,2.0))*.10;\n"+
            " col+=mist*mix(vec3(.58,.64,.61),vec3(.11,.14,.21),uNight);\n"+
            " gl_FragColor=vec4(clamp(col,0.0,1.0),1.0);\n"+
            "}";
        private static final String SAFE_FRAGMENT=
            "precision mediump float; varying vec3 vColor; uniform float uNight; " +
            "void main(){vec3 c=mix(vColor,vColor*vec3(.54,.68,.91),uNight*.70);gl_FragColor=vec4(c,1.0);}";
        private static final String SAFE_SKY_FRAGMENT=
            "precision mediump float; varying vec2 uv; uniform float uNight; " +
            "void main(){float h=clamp((uv.y+1.0)*.5,0.0,1.0);vec3 day=mix(vec3(.68,.80,.81),vec3(.15,.43,.62),h);" +
            "vec3 night=mix(vec3(.10,.13,.23),vec3(.02,.035,.10),h);gl_FragColor=vec4(mix(day,night,uNight),1.0);}";
        private final float[] projection=new float[16],view=new float[16],mvp=new float[16];
        volatile float azimuth=.66f,elevation=.70f,distance=13.6f;
        volatile boolean night=false,reducedMotion=false;
        private volatile boolean realmMode=false;
        private volatile int realmIndex=0,realmStage=0,realmDecorations=0;
        private int biome,width=1,height=1,program,skyProgram,buffer=0,count;
        private int aPosition,aColor,aNormal,aMotion,aMaterial,uMvp,uTime,uBirth,uPlantXZ,uNight;
        private int uAtlas,uHasAtlas,uCamera,materialTexture=0;
        private final AssetManager assetManager;
        private int skyPosition,skyNight,skyTime,skyRealm;
        private final FloatBuffer skyVertices;
        private float createdAt,plantBirth=-100f,plantX=0,plantZ=0;
        private long lastCameraInput=SystemClock.uptimeMillis();
        private List<Integer> trees;
        private List<float[]> spots;
        private Set<String> owned;
        private List<IslandMesh.WorldSceneObject> purchased;
        private int newestPurchase=-1;
        private boolean dirty=true;
        private String failure;
        private final RenderError errorCallback;
        IslandRenderer(int b,List<Integer> t,List<float[]> p,Set<String> u,
                       List<IslandMesh.WorldSceneObject> w,AssetManager assets,RenderError errorCallback){
            this.errorCallback=errorCallback;
            this.assetManager=assets;
            biome=b;trees=new ArrayList<>(t);spots=new ArrayList<>(p);
            owned=new HashSet<>(u);purchased=new ArrayList<>(w);
            float[] corners={-1,-1, 1,-1, -1,1, 1,-1, 1,1, -1,1};
            skyVertices=ByteBuffer.allocateDirect(corners.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            skyVertices.put(corners).position(0);
        }
        void updateData(int b,List<Integer> t,List<float[]> p,Set<String> unlocks,List<IslandMesh.WorldSceneObject> buy,boolean justPurchased){
            biome=b;trees=t;spots=p;owned=unlocks;purchased=buy;
            newestPurchase=justPurchased?Math.max(0,buy.size()-1):-1;
            if(justPurchased && !reducedMotion && !buy.isEmpty()){
                IslandMesh.WorldSceneObject last=buy.get(buy.size()-1);
                float[] pos=IslandMesh.scenePos(last.x,last.y);
                plantX=pos[0];plantZ=pos[1];
                plantBirth=(SystemClock.uptimeMillis()/1000f)-createdAt;
            } else plantBirth=-100f;
            dirty=true;
        }
        private void fail(String why){
            if(failure!=null)return;
            failure=why;
            Log.e("AnchorLivingWorld",why);
            if(errorCallback!=null)errorCallback.onRenderError(why);
        }
        @Override public void onSurfaceCreated(GL10 ignored,EGLConfig config){
            failure=null;
            try {
            try{program=makeProgram(VERTEX,FRAGMENT);}
            catch(RuntimeException shaderError){
                Log.w("AnchorLivingWorld","Advanced material shader unsupported, using colour fallback",shaderError);
                program=makeProgram(VERTEX,SAFE_FRAGMENT);
            }
            try{skyProgram=makeProgram(SKY_VERTEX,SKY_FRAGMENT);}
            catch(RuntimeException skyError){
                Log.w("AnchorLivingWorld","Advanced sky shader unsupported, using gradient fallback",skyError);
                skyProgram=makeProgram(SKY_VERTEX,SAFE_SKY_FRAGMENT);
            }
            aPosition=GLES20.glGetAttribLocation(program,"aPosition");aColor=GLES20.glGetAttribLocation(program,"aColor");
            aNormal=GLES20.glGetAttribLocation(program,"aNormal");aMotion=GLES20.glGetAttribLocation(program,"aMotion");
            aMaterial=GLES20.glGetAttribLocation(program,"aMaterial");
            uMvp=GLES20.glGetUniformLocation(program,"uMvp");uTime=GLES20.glGetUniformLocation(program,"uTime");
            uBirth=GLES20.glGetUniformLocation(program,"uBirth");uPlantXZ=GLES20.glGetUniformLocation(program,"uPlantXZ");
            uNight=GLES20.glGetUniformLocation(program,"uNight");
            uAtlas=GLES20.glGetUniformLocation(program,"uAtlas");
            uHasAtlas=GLES20.glGetUniformLocation(program,"uHasAtlas");
            uCamera=GLES20.glGetUniformLocation(program,"uCamera");
            skyPosition=GLES20.glGetAttribLocation(skyProgram,"aPosition");
            skyNight=GLES20.glGetUniformLocation(skyProgram,"uNight");skyTime=GLES20.glGetUniformLocation(skyProgram,"uTime");
            skyRealm=GLES20.glGetUniformLocation(skyProgram,"uRealm");
            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            GLES20.glDepthFunc(GLES20.GL_LEQUAL);
            GLES20.glDisable(GLES20.GL_CULL_FACE);
            createdAt=SystemClock.uptimeMillis()/1000f;
            plantBirth=-100f;dirty=true;buffer=0;
            materialTexture=loadMaterialAtlas();
            } catch(Exception ex){fail("Graphics setup failed: "+ex.getMessage());}
        }
        @Override public void onSurfaceChanged(GL10 ignored,int w,int h){width=w;height=h;GLES20.glViewport(0,0,w,h);}
        private void createMesh(){
            IslandMesh island=realmMode?IslandMesh.makeRealm(realmIndex,realmStage,realmDecorations):
                IslandMesh.make(biome,trees,spots,-1,owned,purchased,newestPurchase);
            float[] values=island.data();count=island.vertexCount();
            ByteBuffer byteBuffer=ByteBuffer.allocateDirect(values.length*4).order(ByteOrder.nativeOrder());
            FloatBuffer fb=byteBuffer.asFloatBuffer();fb.put(values);fb.position(0);
            if(buffer==0){int[] ids=new int[1];GLES20.glGenBuffers(1,ids,0);buffer=ids[0];}
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,buffer);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER,values.length*4,fb,GLES20.GL_STATIC_DRAW);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,0);
            dirty=false;
        }
        private synchronized void camera(float[] out){
            float a=azimuth,el=elevation,d=distance;
            float x=d*(float)(Math.cos(el)*Math.sin(a)),y=d*(float)Math.sin(el),
                  z=d*(float)(Math.cos(el)*Math.cos(a));
            Matrix.setLookAtM(view,0,x,y,z,0,-.25f,0,0,1,0);
            Matrix.perspectiveM(projection,0,44f,(float)Math.max(1,width)/Math.max(1,height),.1f,80f);
            Matrix.multiplyMM(out,0,projection,0,view,0);
        }
        @Override public void onDrawFrame(GL10 ignored){
            if(failure!=null){
                GLES20.glClearColor(.07f,.13f,.17f,1f);
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);return;
            }
            if(dirty)try{createMesh();}catch(Exception ex){
                fail("World geometry upload failed: "+ex.getMessage());return;
            }
            float now=SystemClock.uptimeMillis()/1000f-createdAt;
            if(!reducedMotion && realmMode && SystemClock.uptimeMillis()-lastCameraInput>5000L){
                azimuth+=.00027f;
            }
            if(reducedMotion)now=0;
            GLES20.glClearColor(.35f,.70f,.78f,1);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);
            GLES20.glDisable(GLES20.GL_DEPTH_TEST);
            GLES20.glUseProgram(skyProgram);
            GLES20.glUniform1f(skyNight,night?1:0);GLES20.glUniform1f(skyTime,now);
            GLES20.glUniform1f(skyRealm,realmMode?realmIndex:0f);
            GLES20.glEnableVertexAttribArray(skyPosition);
            skyVertices.position(0);
            GLES20.glVertexAttribPointer(skyPosition,2,GLES20.GL_FLOAT,false,0,skyVertices);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,6);
            GLES20.glDisableVertexAttribArray(skyPosition);
            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT);
            camera(mvp);
            GLES20.glUseProgram(program);
            GLES20.glUniformMatrix4fv(uMvp,1,false,mvp,0);
            GLES20.glUniform1f(uTime,now);
            GLES20.glUniform1f(uBirth,plantBirth);
            GLES20.glUniform2f(uPlantXZ,plantX,plantZ);
            GLES20.glUniform1f(uNight,night?1f:0f);
            float az=azimuth,el=elevation,dd=distance;
            GLES20.glUniform3f(uCamera,dd*(float)(Math.cos(el)*Math.sin(az)),
                dd*(float)Math.sin(el),dd*(float)(Math.cos(el)*Math.cos(az)));
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,materialTexture);
            GLES20.glUniform1i(uAtlas,0);
            GLES20.glUniform1f(uHasAtlas,materialTexture==0?0f:1f);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,buffer);
            int stride=IslandMesh.STRIDE*4;
            GLES20.glEnableVertexAttribArray(aPosition);GLES20.glVertexAttribPointer(aPosition,3,GLES20.GL_FLOAT,false,stride,0);
            GLES20.glEnableVertexAttribArray(aColor);GLES20.glVertexAttribPointer(aColor,3,GLES20.GL_FLOAT,false,stride,12);
            GLES20.glEnableVertexAttribArray(aNormal);GLES20.glVertexAttribPointer(aNormal,3,GLES20.GL_FLOAT,false,stride,24);
            GLES20.glEnableVertexAttribArray(aMotion);GLES20.glVertexAttribPointer(aMotion,1,GLES20.GL_FLOAT,false,stride,36);
            if(aMaterial>=0){
                GLES20.glEnableVertexAttribArray(aMaterial);
                GLES20.glVertexAttribPointer(aMaterial,1,GLES20.GL_FLOAT,false,stride,40);
            }
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,count);
            GLES20.glDisableVertexAttribArray(aPosition);GLES20.glDisableVertexAttribArray(aColor);
            GLES20.glDisableVertexAttribArray(aNormal);GLES20.glDisableVertexAttribArray(aMotion);
            if(aMaterial>=0)GLES20.glDisableVertexAttribArray(aMaterial);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,0);
        }
        /** Original procedurally authored texture atlas, loaded once per GLES context.
         * Missing/unsupported assets never crash the alarm/task app: shader falls back
         * to vertex colour with material lighting when texture loading fails.
         */
        private int loadMaterialAtlas(){
            Bitmap bitmap=null;
            try(InputStream input=assetManager.open("materials/anchor_atlas_v24.png")){
                BitmapFactory.Options options=new BitmapFactory.Options();
                options.inScaled=false;
                bitmap=BitmapFactory.decodeStream(input,null,options);
                if(bitmap==null)throw new IllegalStateException("Texture atlas decode failed");
                int[] handles=new int[1];
                GLES20.glGenTextures(1,handles,0);
                if(handles[0]==0)throw new IllegalStateException("No OpenGL texture handle");
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,handles[0]);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bitmap,0);
                int error=GLES20.glGetError();
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,0);
                if(error!=GLES20.GL_NO_ERROR){
                    GLES20.glDeleteTextures(1,handles,0);
                    throw new IllegalStateException("Texture atlas upload failed: "+error);
                }
                return handles[0];
            }catch(Exception ex){
                Log.w("AnchorLivingWorld","Material atlas unavailable; shaded-colour fallback: "+ex.getMessage());
                return 0;
            }finally{
                if(bitmap!=null)bitmap.recycle();
            }
        }
        private static int makeProgram(String vert,String frag){
            int vs=compile(GLES20.GL_VERTEX_SHADER,vert),fs=compile(GLES20.GL_FRAGMENT_SHADER,frag);
            int p=GLES20.glCreateProgram();GLES20.glAttachShader(p,vs);GLES20.glAttachShader(p,fs);GLES20.glLinkProgram(p);
            int[] ok=new int[1];GLES20.glGetProgramiv(p,GLES20.GL_LINK_STATUS,ok,0);
            if(ok[0]!=GLES20.GL_TRUE)throw new IllegalStateException("OpenGL link: "+GLES20.glGetProgramInfoLog(p));
            GLES20.glDeleteShader(vs);GLES20.glDeleteShader(fs);return p;
        }
        private static int compile(int kind,String source){
            int shader=GLES20.glCreateShader(kind);GLES20.glShaderSource(shader,source);GLES20.glCompileShader(shader);
            int[] ok=new int[1];GLES20.glGetShaderiv(shader,GLES20.GL_COMPILE_STATUS,ok,0);
            if(ok[0]!=GLES20.GL_TRUE){String error=GLES20.glGetShaderInfoLog(shader);Log.e("AnchorLivingWorld",error);throw new IllegalStateException("OpenGL shader: "+error);}
            return shader;
        }
        /** Ray intersect the island's top surface at y=0.17 and map it back into legacy storage coordinates. */
        float[] pick(float px,float py,int screenW,int screenH){
            if(screenW<=0||screenH<=0)return null;
            width=screenW;height=screenH;
            float[] vp=new float[16],inverse=new float[16],near=new float[4],far=new float[4];
            camera(vp);
            if(!Matrix.invertM(inverse,0,vp,0))return null;
            float ndcX=2f*px/screenW-1f,ndcY=1f-2f*py/screenH;
            Matrix.multiplyMV(near,0,inverse,0,new float[]{ndcX,ndcY,-1,1},0);
            Matrix.multiplyMV(far,0,inverse,0,new float[]{ndcX,ndcY,1,1},0);
            if(Math.abs(near[3])<.00001||Math.abs(far[3])<.00001)return null;
            for(int i=0;i<3;i++){near[i]/=near[3];far[i]/=far[3];}
            float dy=far[1]-near[1];if(Math.abs(dy)<.00001)return null;
            float t=(.16f-near[1])/dy;if(t<0||t>1)return null;
            float xx=near[0]+t*(far[0]-near[0]),zz=near[2]+t*(far[2]-near[2]);
            if(xx*xx/(2.61f*2.61f)+zz*zz/(2.22f*2.22f)>1)return null;
            if(owned.contains("pond")&&(xx+.68f)*(xx+.68f)/(.9f*.9f)+(zz+.60f)*(zz+.60f)/(.7f*.7f)<1)return null;
            if(biome==3 && (xx-.22f)*(xx-.22f)/(1.74f*1.74f)+(zz-.28f)*(zz-.28f)/(1.37f*1.37f)<1)return null;
            if(biome!=3 && owned.contains("great_lake")&&(xx-1.0f)*(xx-1.0f)/(1.08f*1.08f)+(zz+.82f)*(zz+.82f)/(.80f*.80f)<1)return null;
            return new float[]{IslandMesh.clamp(xx/5.2f+.5f,.06f,.94f),
                IslandMesh.clamp((zz+2.2f)/4.4f*.27f+.64f,.63f,.91f)};
        }
    }
}
