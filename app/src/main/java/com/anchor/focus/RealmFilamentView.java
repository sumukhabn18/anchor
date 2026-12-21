package com.anchor.focus;

import android.content.Context;
import android.view.Choreographer;
import android.view.SurfaceView;
import android.widget.FrameLayout;
import android.util.Log;

import com.google.android.filament.Engine;
import com.google.android.filament.Filament;
import com.google.android.filament.Skybox;
import com.google.android.filament.IndirectLight;
import com.google.android.filament.LightManager;
import com.google.android.filament.Texture;
import com.google.android.filament.View;
import com.google.android.filament.android.UiHelper;
import com.google.android.filament.utils.Float3;
import com.google.android.filament.utils.Manipulator;
import com.google.android.filament.utils.ModelViewer;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Asset-backed renderer for all thirteen fantasy realms.
 *  Every realm has a staged master GLB filtered by completed upgrades.
 *  Stage file index comes exclusively from the purchased RealmGameStore ledger.
 *  Filament API version pinned in app/build.gradle.
 */
final class RealmFilamentView extends FrameLayout {
    private static final String TAG="AnchorRealm3D";
    interface FailureListener { void onFailure(String message); }
    private FailureListener failureListener;
    private Runnable readyListener;
    private boolean modelReady = false;
    private boolean initAttempted = false;
    private String latestError = "";
    void setFailureListener(FailureListener callback){failureListener=callback;}
    void setReadyListener(Runnable callback){readyListener=callback;}
    boolean isReady(){return modelReady && viewer!=null && getVisibility()!=GONE;}
    String lastGraphicsError(){return latestError;}
    private void reportFailure(String message){
        modelReady=false;
        latestError=message;
        setVisibility(GONE);
        if(failureListener!=null)failureListener.onFailure(message);
    }
    private SurfaceView surface;
    private ModelViewer viewer;
    private Skybox skybox;
    private IndirectLight indirectLight;
    private Texture skyTexture;
    private int skyRealm=-1;private boolean skyNight;
    private int stage=0,loadedStage=-1,realm=0,loadedRealm=-1,decorMask=0,loadedDecorMask=-1;
    private boolean running=false,animations=true,night=false,bakedLighting=true;
    private long previousFrameNanos=0L;
    private int targetFrameMs=33;
    private Manipulator manipulator;
    // Asset reading and glTF filtering happen off the UI thread; only the GPU upload runs on it.
    private static final ExecutorService LOADER=Executors.newSingleThreadExecutor();
    private int loadGeneration=0;
    private byte[] cachedBytes;private int cachedRealm=-1;
    // Render-on-demand: static scenes stop drawing; touches, loads and drift wake the loop.
    private long awakeUntil=0L,lastTouch=0L;
    private boolean idle=false;
    private static final long WAKE_MS=1600L,DRIFT_AFTER_MS=4000L,DRIFT_FOR_MS=14000L;
    private boolean animated(){
        return animations && viewer!=null && viewer.getAnimator()!=null && viewer.getAnimator().getAnimationCount()>0;
    }
    private void wake(long ms){
        awakeUntil=Math.max(awakeUntil,android.os.SystemClock.uptimeMillis()+ms);
        if(idle && running){idle=false;previousFrameNanos=0;Choreographer.getInstance().postFrameCallback(frameCallback);}
    }
    /** A slow orbit begins after the user lets go, then settles, so the world feels alive without a permanent render loop. */
    private void drift(long now){
        if(!animations || manipulator==null || lastTouch==0)return;
        long since=now-lastTouch;
        if(since<DRIFT_AFTER_MS || since>DRIFT_AFTER_MS+DRIFT_FOR_MS)return;
        float t=(since-DRIFT_AFTER_MS)/(float)DRIFT_FOR_MS;
        float ease=(float)Math.sin(Math.PI*t); // ease in and out of the drift
        int cx=getWidth()/2,cy=getHeight()/2;
        manipulator.grabBegin(cx,cy,false);manipulator.grabUpdate(cx-Math.max(1,Math.round(2.2f*ease)),cy);manipulator.grabEnd();
    }
    private final Choreographer.FrameCallback frameCallback = new Choreographer.FrameCallback(){
        @Override public void doFrame(long frameTimeNanos){
            if(!running || viewer==null)return;
            long now=android.os.SystemClock.uptimeMillis();
            boolean drifting=animations && lastTouch>0 && now-lastTouch<DRIFT_AFTER_MS+DRIFT_FOR_MS;
            boolean needed=animated() || now<awakeUntil || drifting;
            if(previousFrameNanos==0 || frameTimeNanos-previousFrameNanos>=targetFrameMs*1_000_000L){
                try{drift(now);viewer.render(frameTimeNanos);}catch(RuntimeException ex){
                    Log.e(TAG,"Frame rejected",ex);
                    pause();
                    reportFailure("GPU frame failed: "+ex.getClass().getSimpleName());
                    return;
                }
                previousFrameNanos=frameTimeNanos;
            }
            if(!needed){idle=true;return;} // Static scene: stop until something changes.
            if(running)Choreographer.getInstance().postFrameCallback(this);
        }
    };

    RealmFilamentView(Context context){super(context);setClipChildren(true);}
    void setRealm(int newRealm,int nextStage,int newDecorMask){
        int active=RealmGameStore.current(getContext());
        if(!RealmProgress.canVisit(newRealm,active))return;
        int r=newRealm;
        int s=RealmProgress.visualStage(r,active,RealmGameStore.levels(getContext())[r]);
        boolean changed=r!=realm || s!=stage || newDecorMask!=decorMask;
        realm=r;stage=s;decorMask=newDecorMask;
        if(changed && viewer!=null)loadStage();
        else if(viewer!=null && loadedStage<0)loadStage();
    }
    void setReducedMotion(boolean reduced){animations=!reduced;targetFrameMs=reduced?66:33;
        if(viewer!=null)viewer.setAutoPlayAnimations(animations);
        wake(WAKE_MS);
    }
    /** Night by the local clock: moonlight between 19:00 and 05:30. */
    static boolean clockNight(){java.util.Calendar c=java.util.Calendar.getInstance();
        int m=c.get(java.util.Calendar.HOUR_OF_DAY)*60+c.get(java.util.Calendar.MINUTE);return m>=19*60||m<5*60+30;}
    void toggleEvening(){
        night=!night;
        if(viewer!=null && bakedLighting){loadedStage=-1;loadStage();if(isReady())resume();}
        else updateSkybox();
    }
    void setBakedLighting(boolean baked){
        if(bakedLighting==baked)return;
        bakedLighting=baked;
        if(viewer!=null){applyRenderStyle();loadedStage=-1;loadStage();if(isReady())resume();}
    }
    String renderStyle(){return bakedLighting?"Baked daylight / moonlight (vertex colors)":"Experimental live PBR";}
    private void applyRenderStyle(){
        if(viewer==null)return;
        viewer.getView().setAmbientOcclusion(bakedLighting?View.AmbientOcclusion.NONE:View.AmbientOcclusion.SSAO);
        viewer.getView().setToneMapping(bakedLighting?View.ToneMapping.LINEAR:View.ToneMapping.ACES);
        View.BloomOptions bloom=new View.BloomOptions();bloom.enabled=!bakedLighting;
        bloom.strength=0.065f;bloom.resolution=256;viewer.getView().setBloomOptions(bloom);
    }
    void resetCamera(){if(viewer!=null){viewer.resetToDefaultState();lastTouch=0;wake(WAKE_MS);}}
    void retryGraphics(){
        if(!isAttachedToWindow())return;
        latestError="";
        setVisibility(VISIBLE);
        if(viewer!=null){
            // A failed glTF load can leave a usable engine but no visible model.
            // Retry the stage instead of giving up because viewer != null.
            loadedStage=-1; loadedRealm=-1; loadedDecorMask=-1;
            loadStage();
            if(isReady())resume();
        }else{
            initAttempted=false;
            post(this::initAfterLayout);
        }
    }
    boolean isEvening(){return night;}

    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        post(this::initAfterLayout);
    }
    @Override protected void onSizeChanged(int width,int height,int oldWidth,int oldHeight){
        super.onSizeChanged(width,height,oldWidth,oldHeight);
        if(width>1 && height>1 && isAttachedToWindow())post(this::initAfterLayout);
    }
    private void initAfterLayout(){
        if(!isAttachedToWindow() || initAttempted || viewer!=null)return;
        if(getWidth()<2 || getHeight()<2)return; // Wait for the real viewport size.
        initAttempted=true;
        initRenderer();
        resume();
    }
    private void initRenderer(){
        try{
            Filament.init();
            surface=new SurfaceView(getContext());
            addView(surface,new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT));
            // The camera Manipulator uses a separate JNI library. Filament.init()
            // loads the main engine JNI but not necessarily filament-utils-jni.
            // The previous builds failed on Android with nCreateBuilder missing.
            System.loadLibrary("filament-utils-jni");
            manipulator=new Manipulator.Builder()
                .targetPosition(0f,0f,-4f)
                .orbitHomePosition(1.95f,2.65f,-0.75f)
                .viewport(Math.max(1,getWidth()),Math.max(1,getHeight()))
                .build(Manipulator.Mode.ORBIT);
            // Use the widely supported OpenGL ES backend for ordinary Android phones.
            Engine engine = Engine.create(Engine.Backend.OPENGL);
            if(engine==null || !engine.isValid()){
                Log.w(TAG,"OpenGL backend unavailable; trying platform default backend");
                engine=Engine.create();
            }
            if(engine==null || !engine.isValid())
                throw new IllegalStateException("No Filament graphics backend is available");
            viewer=new ModelViewer(surface,engine,
                new UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK),manipulator);
            final ModelViewer touchTarget=viewer;
            surface.setOnTouchListener((v,e)->{lastTouch=android.os.SystemClock.uptimeMillis();wake(WAKE_MS);return touchTarget.onTouch(v,e);});
            viewer.setAutoPlayAnimations(animations);
            // Smooth edges and improve contact shading. The directional sun
            // is supplied by ModelViewer; these add soft PBR environmental fill.
            try {
                viewer.getView().setAntiAliasing(View.AntiAliasing.FXAA);
                applyRenderStyle();
            } catch (RuntimeException optional) {
                Log.w(TAG,"Optional post-processing unavailable", optional);
            }
            try {
                float[] sh=new float[27];
                sh[0]=.68f; sh[1]=.71f; sh[2]=.79f;
                indirectLight=new IndirectLight.Builder()
                    .irradiance(3,sh).intensity(33000f).build(viewer.getEngine());
                viewer.getScene().setIndirectLight(indirectLight);
                updateSkybox();
            } catch (RuntimeException optional) {
                Log.w(TAG,"Environmental lighting fallback",optional);
            }
            loadStage();
        }catch(Throwable ex){
            Log.e(TAG,"Filament startup failed ("+ex.getClass().getSimpleName()+")",ex);
            modelReady=false;
            if(surface!=null){removeView(surface);surface=null;}
            viewer=null;
            // Preserve the native world and the player's existing realm ledger.
            reportFailure("High-detail world unavailable: "+ex.getClass().getSimpleName()+
                (ex.getMessage()==null?"":" · "+ex.getMessage()));
        }
    }
    /** ModelViewer's camera: f/16, 1/125 s, ISO 100. Converts lux-scaled IBL intensity to display values. */
    private static final float EXPOSURE=(float)(1.0/(1.2*(16.0*16.0/(1.0/125.0))));
    private static int srgbByte(float linear){
        float v=Math.max(0f,Math.min(1f,linear));
        v=v<=0.0031308f?v*12.92f:(float)(1.055*Math.pow(v,1/2.4)-0.055);
        return Math.round(v*255f);
    }
    /** A real sky for each realm: a cubemap gradient from horizon glow to zenith with the sun's halo,
     *  stars at night, matched fog, a signature sun angle and colour, and ambient light tinted by the sky. */
    private void updateSkybox(){
        if(viewer==null)return;
        Engine engine=viewer.getEngine();
        RealmAtmosphere.Look look=RealmAtmosphere.of(realm);
        float ibl=night?15500f:33000f;
        float[] toward=RealmAtmosphere.lightDirection(look,night);
        float[] sun={-toward[0],-toward[1],-toward[2]};
        if(skybox==null || skyRealm!=realm || skyNight!=night){
            int n=48;
            float scale=1f/(ibl*EXPOSURE);
            ByteBuffer pixels=ByteBuffer.allocateDirect(n*n*4*6).order(ByteOrder.nativeOrder());
            for(int face=0;face<6;face++)for(int y=0;y<n;y++)for(int x=0;x<n;x++){
                float u=2f*(x+.5f)/n-1f,v=2f*(y+.5f)/n-1f,dx,dy,dz;
                switch(face){ // +X -X +Y -Y +Z -Z
                    case 0: dx=1;dy=-v;dz=-u;break;
                    case 1: dx=-1;dy=-v;dz=u;break;
                    case 2: dx=u;dy=1;dz=v;break;
                    case 3: dx=u;dy=-1;dz=-v;break;
                    case 4: dx=u;dy=-v;dz=1;break;
                    default: dx=-u;dy=-v;dz=-1;break;
                }
                float len=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
                float[] c=RealmAtmosphere.sky(look,dx/len,dy/len,dz/len,sun,night);
                for(int k=0;k<3;k++)pixels.put((byte)srgbByte(RealmAtmosphere.linear(Math.round(c[k]*255f))*scale));
                pixels.put((byte)255);
            }
            pixels.flip();
            Texture texture=new Texture.Builder().width(n).height(n).levels(1)
                .sampler(Texture.Sampler.SAMPLER_CUBEMAP).format(Texture.InternalFormat.SRGB8_A8).build(engine);
            texture.setImage(engine,0,0,0,0,n,n,6,new Texture.PixelBufferDescriptor(pixels,Texture.Format.RGBA,Texture.Type.UBYTE));
            Skybox next=new Skybox.Builder().environment(texture).showSun(false).build(engine);
            viewer.getScene().setSkybox(next);
            if(skybox!=null)engine.destroySkybox(skybox);
            if(skyTexture!=null)engine.destroyTexture(skyTexture);
            skybox=next;skyTexture=texture;skyRealm=realm;skyNight=night;
            // Ambient light takes the colour of this sky: warm bounce in Sol Dorado, violet in Arcane Academy.
            try{
                float[] hor=RealmAtmosphere.linearRgb(night?RealmAtmosphere.nightHorizon(look):look.horizon);
                float[] zen=RealmAtmosphere.linearRgb(night?RealmAtmosphere.nightZenith(look):look.zenith);
                float[] gnd=RealmAtmosphere.linearRgb(look.ground);
                float[] sh=new float[27];
                float lum=0;for(int k=0;k<3;k++)lum+=(hor[k]*.5f+zen[k]*.3f+gnd[k]*.2f)/3f;
                float norm=.72f/Math.max(.02f,lum);
                for(int k=0;k<3;k++){
                    float avg=hor[k]*.5f+zen[k]*.3f+gnd[k]*.2f;
                    sh[k]=Math.min(1.4f,avg*norm);                 // L00
                    sh[3+k]=Math.max(-.5f,Math.min(.5f,(zen[k]-gnd[k])*norm*.35f)); // L1-1: sky above, ground below
                }
                IndirectLight light=new IndirectLight.Builder().irradiance(3,sh).intensity(ibl).build(engine);
                viewer.getScene().setIndirectLight(light);
                if(indirectLight!=null)engine.destroyIndirectLight(indirectLight);
                indirectLight=light;
            }catch(RuntimeException optional){Log.w(TAG,"Realm ambient light unavailable",optional);}
        }
        try{
            // Aerial perspective: distant terrain fades into the realm's own horizon, giving depth and scale.
            float[] fogColor=RealmAtmosphere.linearRgb(night?RealmAtmosphere.nightHorizon(look):look.horizon);
            View.FogOptions fog=new View.FogOptions();
            fog.enabled=true;fog.cutOffDistance=40f;fog.distance=1.6f;fog.density=look.fogDensity+(night?.05f:0f);fog.height=-1.2f;fog.heightFalloff=.9f;
            fog.maximumOpacity=Math.min(.7f,.32f+look.fogDensity*1.4f+(night?.1f:0f));fog.color=fogColor;fog.inScatteringStart=0f;fog.inScatteringSize=-1f;
            viewer.getView().setFogOptions(fog);
        }catch(RuntimeException optional){Log.w(TAG,"Fog unavailable",optional);}
        // Each realm has its own sun: high white noon in Sol Dorado, low amber dusk in the Astral Bazaar, silver moon at night.
        LightManager lm=viewer.getEngine().getLightManager();
        int sunLight=lm.getInstance(viewer.getLight());
        if(sunLight!=0){
            lm.setDirection(sunLight,toward[0],toward[1],toward[2]);
            float[] col=RealmAtmosphere.linearRgb(night?RealmAtmosphere.mix(look.sunColor,0xA8C0FF,.7f):look.sunColor);
            float max=Math.max(col[0],Math.max(col[1],col[2]));
            lm.setColor(sunLight,col[0]/max,col[1]/max,col[2]/max);
            lm.setIntensity(sunLight,night?26000f:72000f*look.sunStrength);
        }
        if(indirectLight!=null)indirectLight.setIntensity(ibl);
        wake(WAKE_MS);
    }
    private void loadStage(){
        if(viewer==null || (stage==loadedStage && realm==loadedRealm && decorMask==loadedDecorMask))return;
        modelReady=false;
        final int gen=++loadGeneration;
        final int r=realm,st=stage,mask=decorMask;final boolean baked=bakedLighting,dark=night;
        final byte[] cached=cachedRealm==r?cachedBytes:null;
        final String asset=String.format(Locale.US,"worlds/%1$s/%1$s_master.glb",RealmCatalog.ASSET_KEYS[r]);
        final android.content.res.AssetManager assets=getContext().getAssets();
        LOADER.execute(()->{
            try{
                byte[] bytes=cached;
                if(bytes==null){
                    try(InputStream input=assets.open(asset);ByteArrayOutputStream output=new ByteArrayOutputStream(1024*1024)){
                        byte[] chunk=new byte[65536];int n;
                        while((n=input.read(chunk))!=-1)output.write(chunk,0,n);
                        bytes=output.toByteArray();
                    }
                }
                final byte[] raw=bytes;
                final ByteBuffer data=GlbStageFilter.filter(raw,st,mask,baked,dark,r);
                post(()->finishLoad(gen,r,st,mask,raw,data,asset));
            }catch(Exception ex){
                post(()->{if(gen!=loadGeneration)return;Log.e(TAG,"Failed loading realm "+r+" stage "+st,ex);pause();
                    reportFailure("World asset loading failed: "+ex.getClass().getSimpleName()+(ex.getMessage()==null?"":" · "+ex.getMessage()));});
            }
        });
    }
    private void finishLoad(int gen,int r,int st,int mask,byte[] raw,ByteBuffer data,String asset){
        if(gen!=loadGeneration || viewer==null)return; // A newer request or teardown superseded this one.
        try{
            boolean sameRealm=loadedRealm==r;
            viewer.loadModelGlb(data);
            if(viewer.getAsset()==null)throw new IllegalStateException("glTF loader rejected "+asset);
            // Authored cities use world-scale coordinates, so always frame them in the unit cube.
            // Within the same realm keep the user's orbit; a new realm starts from its home view.
            if(sameRealm)viewer.transformToUnitCube(new Float3(0f,0f,-4f));
            else{viewer.resetToDefaultState();
                // Arriving in a realm: a slow establishing orbit, then the scene rests (no permanent render loop).
                if(animations)lastTouch=android.os.SystemClock.uptimeMillis()-DRIFT_AFTER_MS+900;}
            viewer.setAutoPlayAnimations(animations);
            cachedBytes=raw;cachedRealm=r;
            loadedStage=st;loadedRealm=r;loadedDecorMask=mask;
            try{updateSkybox();}catch(RuntimeException optional){Log.w(TAG,"Optional world lighting unavailable",optional);}
            modelReady=true;latestError="";
            Log.i(TAG,"Filament model ready: "+asset+" stage="+st+" animations="+(viewer.getAnimator()==null?0:viewer.getAnimator().getAnimationCount()));
            resume();wake(WAKE_MS);
            if(readyListener!=null)readyListener.run();
            if(stage!=loadedStage||realm!=loadedRealm||decorMask!=loadedDecorMask)loadStage();
        }catch(Exception ex){
            Log.e(TAG,"Failed loading realm "+r+" stage "+st,ex);
            pause();
            reportFailure("World asset loading failed: "+ex.getClass().getSimpleName()+(ex.getMessage()==null?"":" · "+ex.getMessage()));
        }
    }
    void resume(){
        if(!isAttachedToWindow() || viewer==null || running)return;
        running=true;idle=false;previousFrameNanos=0;awakeUntil=android.os.SystemClock.uptimeMillis()+WAKE_MS;
        Choreographer.getInstance().postFrameCallback(frameCallback);
    }
    void pause(){running=false;idle=false;Choreographer.getInstance().removeFrameCallback(frameCallback);}
    @Override protected void onDetachedFromWindow(){
        pause();
        // Release additional PBR fill lighting before ModelViewer destroys its Engine.
        if(viewer!=null && indirectLight!=null){
            try{viewer.getScene().setIndirectLight(null);
                viewer.getEngine().destroyIndirectLight(indirectLight);}catch(RuntimeException ex){Log.w(TAG,"IBL teardown",ex);}
            indirectLight=null;
        }
        // ModelViewer has a SurfaceView detachment callback that destroys engine
        // resources. Avoid calling destroy() twice.
        super.onDetachedFromWindow();
        loadGeneration++;
        skybox=null;skyTexture=null;skyRealm=-1; // Destroyed with the engine by ModelViewer's detach callback.
        viewer=null;manipulator=null;modelReady=false;initAttempted=false;
        loadedStage=-1;loadedRealm=-1;loadedDecorMask=-1;
        if(surface!=null){removeView(surface);surface=null;}
    }
}
