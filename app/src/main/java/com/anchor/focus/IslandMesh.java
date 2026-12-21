package com.anchor.focus;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.Collections;

/** Pure Java low-poly island generator. Geometry includes per-vertex material indices for the original texture atlas.
 * It remains deterministic, offline and compatible with the previous saved-game format.
 * Each vertex uses: xyz, rgb, normal xyz, motion, material => 11 floats.
 */
final class IslandMesh {
    static final int STRIDE = 11;
    private int materialHint=0;
    private final FloatList vertices = new FloatList(65536);
    private final Random random;
    private int biome;
    private final Set<String> unlocked;
    IslandMesh(long seed, int biome, Set<String> owned) { this.random=new Random(seed); this.biome=biome;this.unlocked=owned; }
    IslandMesh(long seed,int biome){this(seed,biome,Collections.<String>emptySet());}
    float[] data() { return vertices.toArray(); }
    int vertexCount() { return vertices.size()/STRIDE; }
    static float clamp(float a,float lo,float hi){return Math.max(lo,Math.min(hi,a));}

    private static final class FloatList {
        private float[] a; private int n;
        FloatList(int cap){a=new float[cap];}
        void add(float x){if(n==a.length) a=java.util.Arrays.copyOf(a,a.length*2);a[n++]=x;}
        int size(){return n;}
        float[] toArray(){return java.util.Arrays.copyOf(a,n);}
    }
    private void point(float x,float y,float z,float r,float g,float b,
                       float nx,float ny,float nz,float motion) {
        vertices.add(x);vertices.add(y);vertices.add(z);
        vertices.add(r);vertices.add(g);vertices.add(b);
        vertices.add(nx);vertices.add(ny);vertices.add(nz);vertices.add(motion);
        int material = motion < -0.5f ? 7 : motion > 5.5f ? 11 :
            (motion > 0.5f && motion < 1.5f ? (materialHint==4 ? 4 : 13) : materialHint);
        vertices.add(material);
    }
    void tri(float[] a,float[] b,float[] c,int rgb,float motion){
        float ax=b[0]-a[0],ay=b[1]-a[1],az=b[2]-a[2];
        float bx=c[0]-a[0],by=c[1]-a[1],bz=c[2]-a[2];
        float nx=ay*bz-az*by,ny=az*bx-ax*bz,nz=ax*by-ay*bx;
        float size=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
        if(size<.00001f)return;
        nx/=size;ny/=size;nz/=size;
        float red=((rgb>>16)&255)/255f,green=((rgb>>8)&255)/255f,blue=(rgb&255)/255f;
        point(a[0],a[1],a[2],red,green,blue,nx,ny,nz,motion);
        point(b[0],b[1],b[2],red,green,blue,nx,ny,nz,motion);
        point(c[0],c[1],c[2],red,green,blue,nx,ny,nz,motion);
    }
    private static float[] pt(float x,float y,float z){return new float[]{x,y,z};}
    void quad(float[] a,float[] b,float[] c,float[] d,int color,float motion){tri(a,b,c,color,motion);tri(a,c,d,color,motion);}
    private static int blend(int a,int b,float f) {
        f=clamp(f,0,1);int r=(int)(((a>>16)&255)*(1-f)+((b>>16)&255)*f);
        int g=(int)(((a>>8)&255)*(1-f)+((b>>8)&255)*f);
        int bl=(int)((a&255)*(1-f)+(b&255)*f);return (r<<16)|(g<<8)|bl;
    }
    private float variation(float amount){return (random.nextFloat()-.5f)*amount;}
    private float[] perimeter(float t,float radius,float height) {
        float ripple=1f+.055f*(float)Math.sin(t*5f)+.040f*(float)Math.cos(t*9f);
        return pt((float)Math.cos(t)*radius*ripple, height, (float)Math.sin(t)*radius*ripple*.83f);
    }
    private static final int[][] PALETTES={
        {0x86D797,0x3C8E74,0x37566D,0x76C4D9,0xE9C485},
        {0x77D5AF,0x277F83,0x3C6A74,0x6BCCD4,0xE3BE88},
        {0xB4D0A6,0x668E91,0x677A8D,0x72B5DC,0xD5BCA1},
        {0xC5EEAD,0x439B8B,0x606A85,0x74D5ED,0xF9DCBB}
    };
    void terrain(){
        int[] pal=PALETTES[Math.max(0,Math.min(3,biome))];
        final int n=64;float[][] top=new float[n][3],mid=new float[n][3],lower=new float[n][3];
        for(int i=0;i<n;i++){
            float t=(float)(2*Math.PI*i/n);
            top[i]=perimeter(t,2.85f,.08f+.04f*(float)Math.sin(t*5));
            mid[i]=perimeter(t,2.72f,-.66f+variation(.10f));
            lower[i]=perimeter(t,2.24f,-1.33f+variation(.16f));
        }
        float[] point=pt(0,-1.86f,0);
        for(int i=0;i<n;i++){
            int j=(i+1)%n;
            // Cliff: fractured polygon sides with contrast and bottom taper.
            int face=blend(pal[2],0x32434E,.10f+(i%7)*.052f);
            quad(top[i],mid[i],mid[j],top[j],face,0);
            quad(mid[i],lower[i],lower[j],mid[j],blend(face,0x182E3D,.32f),0);
            tri(lower[j],lower[i],point,blend(face,0x172A33,.58f),0);
        }
        // Top terrain: several radial rings, tinted tiles and random flowers on top.
        float[] rings={0,.55f,1.22f,1.93f,2.83f};
        for(int ring=0;ring<rings.length-1;ring++){
            int tiles=64;
            for(int i=0;i<tiles;i++){
                float t0=(float)(2*Math.PI*i/tiles),t1=(float)(2*Math.PI*(i+1)/tiles);
                float[] a=perimeter(t0,rings[ring],.15f-.02f*ring);
                float[] b=perimeter(t1,rings[ring],.15f-.02f*ring);
                float[] c=perimeter(t1,rings[ring+1],.14f-.018f*(ring+1));
                float[] d=perimeter(t0,rings[ring+1],.14f-.018f*(ring+1));
                int ground=unlocked.contains("grass")?
                    blend(pal[0],pal[1],clamp(.10f+ring*.15f+variation(.25f),0,.8f)):
                    unlocked.contains("soil")?blend(0x9D8164,0x6D6556,clamp(.20f+variation(.20f),0,.8f)):
                    blend(0xB5A17E,0x826F60,clamp(.17f+ring*.04f+variation(.22f),0,.85f));
                quad(a,b,c,d,ground,0);
            }
        }
        // Warm sandy ridge along edges, broken into small facets.
        for(int i=0;i<64;i++){
            float t0=(float)(2*Math.PI*i/64),t1=(float)(2*Math.PI*(i+1)/64);
            float[] inner=perimeter(t0,2.53f,.10f),outer=perimeter(t0,2.83f,.11f);
            float[] outer2=perimeter(t1,2.83f,.11f),inner2=perimeter(t1,2.53f,.10f);
            if(i%3!=0)quad(inner,outer,outer2,inner2,unlocked.contains("grass")?blend(pal[4],pal[0],.43f):0xB69B72,0);
        }
        // The player earns the river, pond, bridge and waterfall. None appear on barren land.
        if(biome!=3 && unlocked.contains("pond")){
            disc(-.68f,.178f,-.60f,.88f,.67f,0x258BA0,0x5EC4C9,-2f);
            for(int k=0;k<10;k++){
                float angle=k*2.4f,rad=.18f+(k%3)*.16f;
                float x=-.68f+(float)Math.cos(angle)*rad,z=-.60f+(float)Math.sin(angle)*rad*.75f;
                disc(x,.195f,z,.07f,.055f,k%3==0?0x9DDD9B:0x4FA986,0xB2E8A2,0);
            }
        }
        if(unlocked.contains("great_lake") && biome!=3){
            // The great lake is purchased in the main island long before the final sanctuary.
            disc(1.00f,.187f,-.82f,1.05f,.77f,0x286FA2,0x7ADCD9,-2f);
            disc(1.03f,.190f,-.79f,.84f,.59f,0x268DAD,0x91E2DE,-2f);
        }
        if(biome==3 && unlocked.contains("elysium")){
            // An immense paid-for lake, approximately three island units across.
            // Concentric facets are animated via the GPU water-motion channel.
            disc(.22f,.195f,.28f,1.70f,1.33f,0x237DAB,0x8AE6E3,-2f);
            disc(.22f,.199f,.28f,1.46f,1.13f,0x37A0C2,0x96F1E9,-2f);
            for(int i=0;i<52;i++){
                float a=(float)(i*2*Math.PI/52f);
                float x=.22f+(float)Math.cos(a)*1.80f, z=.28f+(float)Math.sin(a)*1.46f;
                tuft(x,z,.07f,i%3==0);
                if(i%4==0)rock(x,z,.11f,0xCAB9A2);
            }
            // Lotus pads float on the water surface; reeds and mist surround the shore.
            for(int i=0;i<26;i++){
                float a=(float)(i*2.39996f),rr=.40f+(i%4)*.25f;
                float x=.22f+(float)Math.cos(a)*rr,z=.28f+(float)Math.sin(a)*rr*.70f;
                disc(x,.210f,z,.075f,.052f,0x3B9B76,0xBDE7A5,-2f);
                if(i%4==0)sphere(x,.235f,z,.055f,0xFFD1E2,1);
            }
        }
        if(biome!=3 && unlocked.contains("river")){
            float[][] water={{-.35f,-.18f},{-.03f,.12f},{.10f,.45f},{.26f,.80f},{.58f,1.15f},{.84f,1.50f},{1.08f,1.85f}};
            for(int i=0;i<water.length-1;i++){
                float x=water[i][0],z=water[i][1],xx=water[i+1][0],zz=water[i+1][1];
                float dx=xx-x,dz=zz-z;float len=(float)Math.hypot(dx,dz);
                float nx=-dz/len*.20f,nz=dx/len*.20f;
                quad(pt(x+nx,.183f,z+nz),pt(xx+nx,.183f,zz+nz),
                    pt(xx-nx,.183f,zz-nz),pt(x-nx,.183f,z-nz),i%2==0?0x4DBDCA:0x62C8CB,-2f);
            }
        }
        if(biome==1 && unlocked.contains("river")){
            // Riverlands has its own broad meandering side-channel and wetlands.
            disc(-1.44f,.184f,1.07f,.67f,.40f,0x368CA5,0x6CCBD5,-2f);
            quad(pt(-1.72f,.19f,.75f),pt(-1.55f,.19f,.96f),pt(-.62f,.19f,.16f),pt(-.83f,.19f,-.09f),0x66BDD0,-2f);
            if(unlocked.contains("meadow"))for(int k=0;k<20;k++){
                float ang=k*2.39f,rad=.37f+.08f*(k%4);
                tuft(-1.44f+(float)Math.cos(ang)*rad,1.07f+(float)Math.sin(ang)*rad*.7f,.11f,k%3==0);
            }
        }
        if(biome!=3 && unlocked.contains("bridge")){
            for(int k=0;k<7;k++){
                float zz=.70f+k*.080f;
                box(.31f,.29f,zz,.91f,.075f,.069f,0xA07853);
            }
            for(float px:new float[]{-.11f,.75f})for(float pz:new float[]{.68f,1.25f})box(px,.46f,pz,.07f,.35f,.07f,0x84614C);
        }
        if(biome!=3 && unlocked.contains("waterfall")){
            quad(pt(.89f,.15f,1.78f),pt(1.19f,.15f,1.85f),pt(1.04f,-1.19f,1.86f),
                 pt(.77f,-1.07f,1.75f),0x69D4DE,-2f);
            disc(.93f,-1.14f,1.85f,.25f,.21f,0x48A5BD,0x95E2F4,-2f);
        }
        // Rocks around the beach and pond edge.
        for(int i=0;i<22;i++){
            float t=i*2.399f;float rr=1.9f+(i%4)*.15f;
            rock((float)Math.cos(t)*rr,(float)Math.sin(t)*rr*.78f,
                .13f+(i%3)*.048f,i%3==0?0xA2B7A1:0x748D8F);
        }
        // Nothing living appears before it has been restored with earned points.
        if(biome!=3 && unlocked.contains("meadow")){
            for(int i=0;i<190;i++){
                float t=random.nextFloat()*(float)(2*Math.PI);
                float rr=(float)Math.sqrt(random.nextFloat())*2.42f;
                float x=(float)Math.cos(t)*rr,z=(float)Math.sin(t)*rr*.82f;
                if(unlocked.contains("pond")&&(x+.68f)*(x+.68f)/.85f+(z+.60f)*(z+.60f)/.5f<1f)continue;
                if(unlocked.contains("river")&&z>.4f&&x>.0f&&x<1.3f&&Math.abs(z-1.2f)<.35f)continue;
                tuft(x,z,.055f+random.nextFloat()*.10f,random.nextFloat()<.37f);
            }
            for(int i=0;i<8;i++){
                float t=(float)(i*2.399f);
                butterfly((float)Math.cos(t)*1.8f,.70f+(i%3)*.21f,(float)Math.sin(t)*1.4f,i%2==0?0xF6C877:0xDFB4ED);
            }
        } else {
            // Splintered earth and dry stumps emphasize the initial barren stage.
            for(int i=0;i<22;i++){
                float t=(float)(i*2.399f),rad=1.0f+(i%4)*.3f;
                float x=(float)Math.cos(t)*rad,z=(float)Math.sin(t)*rad*.8f;
                box(x,.17f,z,.04f,.025f,.17f,0x544E48);
                if(i%5==0)box(x,.23f,z,.10f,.12f,.10f,0x635042);
            }
        }
        // Slow-moving clouds beyond the island and drifting leaves near its edge.
        for(int i=0;i<5;i++){
            float x=-2.7f+i*1.4f,z=-2.8f+(i%2)*.7f;
            sphere(x,2.1f+(i%3)*.21f,z,.39f,0xF6FAE8,3f);
            sphere(x+.32f,2.04f+(i%3)*.21f,z,.31f,0xE4F3ED,3f);
        }
        for(int i=0;i<12;i++){
            float a=(float)(i*2.399f);
            float x=(float)Math.cos(a)*2.35f,z=(float)Math.sin(a)*1.7f;
            tri(pt(x,.4f,z),pt(x+.06f,.43f,z+.04f),pt(x+.04f,.39f,z+.09f),
                i%2==0?0xFFD39A:0xF1A9A7,3);
        }
        if(unlocked.contains("grass")){
            box(-1.78f,.30f,-.14f,.04f,.54f,.05f,0x805B46);
            box(-1.37f,.30f,-.14f,.04f,.54f,.05f,0x805B46);
            box(-1.57f,.61f,-.14f,.54f,.20f,.09f,0xA47B58);
        }
        if(biome!=3 && unlocked.contains("village"))for(int i=0;i<2;i++){
            float z=i==0?.3f:1.7f;
            box(-.66f,.38f,z,.06f,.48f,.06f,0x785A4E);
            box(-.66f,.67f,z,.20f,.17f,.20f,0xFCE0A1);
        }
        if(biome!=3 && unlocked.contains("mountains")){
            mountains();
            if(biome==2){
                // Highland region has additional ridges and larger rocks.
                for(int j=0;j<4;j++){
                    float bx=-1.8f+j*1.18f,bz=-1.46f+((j%2)*.35f);
                    cone(bx,.18f,bz,.47f,1.18f+(j%3)*.31f,0x83909A,0);
                    if(unlocked.contains("snow"))cone(bx,1.13f+(j%3)*.20f,bz,.16f,.25f,0xECF6ED,0);
                }
            }
        }
        if(biome!=3 && unlocked.contains("cottage"))house(-1.3f,-.55f,.9f,0xA27652);
        if(biome!=3 && unlocked.contains("village")){
            house(-1.86f,.93f,.60f,0xB28963);house(-.85f,1.26f,.67f,0xB88A68);
            house(-2.02f,-.16f,.57f,0xBCA17F);
        }
        if(biome!=3 && unlocked.contains("lighthouse"))lighthouse(1.88f,-.63f);
        if(biome!=3 && unlocked.contains("castle"))castle(.78f,-.92f,false);
        if(biome!=3 && unlocked.contains("citadel"))castle(-1.16f,-1.2f,true);
        if(biome!=3 && unlocked.contains("fox"))fox(-1.30f,.84f);
        if(biome!=3 && unlocked.contains("deer"))deer(1.44f,-1.08f);
        if(biome!=3 && unlocked.contains("birds"))for(int k=0;k<7;k++)butterfly(-1.8f+k*.53f,1.6f+(k%3)*.15f,-1.1f+k*.12f,0xF5E8CD);
        if(biome==3 && unlocked.contains("elysium"))elysianSanctuary();
    }
    /** True 3D endgame scene, visible ONLY after the expensive final realm is earned. */
    private void elysianSanctuary(){
        // A ring of majestic ornamental trees keeps the huge lake unobstructed.
        for(int i=0;i<30;i++){
            float a=(float)(i*2.39996323),rad=2.06f+(i%5)*.08f;
            float x=(float)Math.cos(a)*rad,z=(float)Math.sin(a)*rad*.82f;
            if(z>0.58f || (x<-.55f&&z<-.65f))continue; // open foreground view of lake and palace terrace
            tree(x,z,.69f+(i%4)*.11f,(i%5==0?2:i%3==0?4:0),0);
        }
        // Thousands of bright tulip petals are suggested with small, actual 3D stems.
        for(int i=0;i<210;i++){
            float a=(float)(i*2.39996323),rad=1.83f+(i%7)*.12f;
            float x=(float)Math.cos(a)*rad,z=(float)Math.sin(a)*rad*.83f;
            if((x+.9f)*(x+.9f)+(z+1.45f)*(z+1.45f)<1.35f)continue;
            tulip(x,z,i%5);
        }
        // Palace terraces overlook the lake. Multiple colonnades, towers, golden roofs.
        palace(-1.43f,-1.25f);
        // Ornamented walkway across a small inlet; ducks drifting over the lake.
        for(int i=0;i<14;i++){
            float z=-.34f+i*.10f;
            box(-.58f,.25f,z,.33f,.10f,.086f,0xD9C5AA);
            if(i%3==0)for(float x:new float[]{-.81f,-.35f})box(x,.38f,z,.045f,.28f,.05f,0xF1E6D9);
        }
        for(int i=0;i<7;i++){
            float a=i*2.399f;float x=.22f+(float)Math.cos(a)*(.55f+(i%3)*.18f);
            float z=.28f+(float)Math.sin(a)*(.42f+(i%3)*.12f);
            sphere(x,.28f,z,.10f,0xFFF8E6,5f);
            sphere(x+.08f,.29f,z,.045f,0xFFF7E8,5f);
            cone(x+.14f,.27f,z,.035f,.07f,0xE6B45B,5f);
        }
    }
    private void tulip(float x,float z,int variety){
        int[] shades={0xE95E74,0xFFC15B,0xF5A8D4,0xF1DF9F,0x9C81C8};
        box(x,.245f,z,.022f,.14f,.022f,0x438D59);
        cone(x,.32f,z,.046f,.116f,shades[Math.floorMod(variety,shades.length)],1f);
        for(int k=0;k<3;k++){
            float a=k*2.0944f;
            cone(x+(float)Math.cos(a)*.026f,.36f,z+(float)Math.sin(a)*.026f,.032f,.07f,
                 blend(shades[Math.floorMod(variety,shades.length)],0xFFFFFF,.17f),1f);
        }
    }
    private void palace(float x,float z){
        box(x,.25f,z,1.65f,.25f,1.13f,0xE6D8CA);
        box(x,.63f,z,1.47f,.57f,.92f,0xFFF2DE);
        box(x,1.0f,z,.84f,.34f,.67f,0xE7CFAF);
        box(x,1.28f,z,.70f,.20f,.56f,0xF3DFB6);
        for(int i=-2;i<=2;i++){
            float xx=x+i*.29f;
            for(float zz:new float[]{z-.50f,z+.50f}){
                box(xx,.67f,zz,.073f,.70f,.073f,0xFAF4E9);
                box(xx,.99f,zz,.15f,.09f,.15f,0xD3B28C);
            }
        }
        for(float side:new float[]{-1f,1f}){
            float towerX=x+side*.83f;
            box(towerX,.85f,z,.27f,1.22f,.30f,0xF5EDE2);
            cone(towerX,1.45f,z,.25f,.50f,0xBFC7C8,0);
            box(towerX,1.89f,z,.018f,.38f,.018f,0xD0BA8C);
            boxMotion(towerX+.15f,1.94f,z,.26f,.15f,.016f,0xE6B56F,1);
        }
        cone(x,1.36f,z,.44f,.55f,0xDFB77A,0);
        box(x,.50f,z+.49f,.22f,.57f,.055f,0xB48B70);
        for(int i=-1;i<=1;i++)box(x+i*.28f,.85f,z+.50f,.13f,.19f,.06f,0x8ACCD1);
        // Sparkling light points above the palace, under gentle wind motion.
        for(int i=0;i<13;i++){
            float a=i*2.399f;
            sphere(x+(float)Math.cos(a)*.66f,1.6f+(i%4)*.13f,
                   z+(float)Math.sin(a)*.48f,.025f,0xFFE8AF,3f);
        }
    }
    private void mountains(){
        for(int i=0;i<3;i++){
            float x=-1.85f+i*1.32f,z=-1.60f+(i%2)*.1f;
            float h=1.45f+(i%2)*.65f,base=.63f+(i%2)*.14f;
            int stone=i%2==0?0x78848A:0x687987;
            cone(x,.17f,z,base,h,stone,0);
            if(unlocked.contains("snow"))cone(x,.17f+h*.72f,z,base*.26f,h*.30f,0xE4F4F1,0);
            for(int k=0;k<4;k++){
                float angle=k*1.57f;
                rock(x+(float)Math.cos(angle)*base*.48f,z+(float)Math.sin(angle)*base*.48f,.14f,0x78878C);
            }
        }
    }
    private void house(float x,float z,float scale,int walls){
        box(x,.22f+scale*.29f,z,.70f*scale,.56f*scale,.62f*scale,walls);
        // high-pitched roof and little front porch
        cone(x,.22f+.56f*scale,z,.54f*scale,.34f*scale,0x7D4A46,0);
        box(x,.27f,z+.32f*scale,.17f*scale,.28f*scale,.025f,0xF4C67C);
        box(x-.22f*scale,.47f,z+.32f*scale,.12f*scale,.14f*scale,.028f,0x88D7D7);
        box(x+.22f*scale,.47f,z+.32f*scale,.12f*scale,.14f*scale,.028f,0x88D7D7);
        box(x+.22f*scale,.77f*scale+.20f,z-.06f*scale,.12f*scale,.36f*scale,.14f*scale,0x897D70);
    }
    private void lighthouse(float x,float z){
        // tapered-looking stone shaft with a visible lantern chamber
        cone(x,.14f,z,.33f,1.45f,0xF1ECE0,0);
        box(x,1.60f,z,.53f,.14f,.53f,0x4D636F);
        box(x,1.78f,z,.35f,.31f,.35f,0xFFD78B);
        cone(x,1.93f,z,.35f,.26f,0xA55C50,0);
        box(x,1.05f,z+.16f,.16f,.21f,.05f,0x4E929C);
    }
    private void castle(float x,float z,boolean sky){
        float s=sky?.82f:1f;
        int stone=sky?0xA4ACD0:0xC8C5B7;
        box(x,.39f,z,1.65f*s,.46f*s,1.23f*s,0x657A7B);
        // perimeter walls and four crenellated watchtowers
        for(int side=-1;side<=1;side+=2){
            for(int front=-1;front<=1;front+=2){
                float tx=x+side*.73f*s,tz=z+front*.52f*s;
                box(tx,.51f*s+.18f,tz,.35f*s,.79f*s,.35f*s,stone);
                cone(tx,.89f*s+.17f,tz,.30f*s,.40f*s,sky?0x7C73B3:0x55778A,0);
                for(int k=0;k<3;k++)box(tx+.21f*s*(k-1),.80f*s+.17f,tz+.18f*s,.07f*s,.14f*s,.07f*s,stone);
            }
        }
        box(x,.69f*s+.12f,z,.65f*s,1.10f*s,.66f*s,stone);
        cone(x,1.24f*s+.13f,z,.48f*s,.60f*s,sky?0x8675C4:0x537A88,0);
        box(x,.28f*s,z+.64f*s,.35f*s,.43f*s,.04f,0x684A3C);
        for(int j=0;j<3;j++){
            box(x+(j-1)*.30f*s,.73f*s+.12f,z+.35f*s,.09f*s,.15f*s,.03f,0x77B7C1);
        }
        // animated ceremonial banner atop the keep
        box(x,1.89f*s+.12f,z,.035f, .65f*s,.035f,0x7C7160);
        boxMotion(x+.18f*s,1.98f*s+.12f,z,.34f*s,.19f*s,.025f,sky?0xD2BAFC:0xE1B77D,1);
    }
    void disc(float cx,float y,float cz,float rx,float rz,int dark,int light,float motion){
        final int n=32;for(int i=0;i<n;i++){
            float a=(float)(i*2*Math.PI/n),b=(float)((i+1)*2*Math.PI/n);
            float[] center=pt(cx,y,cz),p0=pt(cx+(float)Math.cos(a)*rx,y,cz+(float)Math.sin(a)*rz),
                p1=pt(cx+(float)Math.cos(b)*rx,y,cz+(float)Math.sin(b)*rz);
            tri(center,p0,p1,blend(dark,light,(float)i/n*.7f),motion);
        }
    }
    void box(float x,float y,float z,float w,float h,float depth,int color){
        float l=x-w/2,r=x+w/2,b=y-h/2,t=y+h/2,front=z+depth/2,back=z-depth/2;
        quad(pt(l,b,front),pt(r,b,front),pt(r,t,front),pt(l,t,front),color,0);
        quad(pt(r,b,back),pt(l,b,back),pt(l,t,back),pt(r,t,back),blend(color,0x000000,.22f),0);
        quad(pt(l,t,front),pt(r,t,front),pt(r,t,back),pt(l,t,back),blend(color,0xFFFFFF,.12f),0);
        quad(pt(l,b,back),pt(l,b,front),pt(l,t,front),pt(l,t,back),blend(color,0x000000,.15f),0);
        quad(pt(r,b,front),pt(r,b,back),pt(r,t,back),pt(r,t,front),color,0);
    }
    private void boxMotion(float x,float y,float z,float w,float h,float depth,int color,float motion){
        float l=x-w/2,r=x+w/2,b=y-h/2,t=y+h/2,front=z+depth/2,back=z-depth/2;
        quad(pt(l,b,front),pt(r,b,front),pt(r,t,front),pt(l,t,front),color,motion);
        quad(pt(r,b,back),pt(l,b,back),pt(l,t,back),pt(r,t,back),blend(color,0x000000,.22f),motion);
        quad(pt(l,t,front),pt(r,t,front),pt(r,t,back),pt(l,t,back),blend(color,0xFFFFFF,.12f),motion);
        quad(pt(l,b,back),pt(l,b,front),pt(l,t,front),pt(l,t,back),blend(color,0x000000,.15f),motion);
        quad(pt(r,b,front),pt(r,b,back),pt(r,t,back),pt(r,t,front),color,motion);
    }
    /** A little woodland companion appears after the player has grown a real grove. */
    void fox(float x,float z){
        final float m=5f;
        sphere(x,.42f,z,.22f,0xDE8746,m);
        sphere(x+.21f,.47f,z,.135f,0xF09C60,m);
        cone(x+.24f,.54f,z-.065f,.045f,.14f,0xF4B78B,m);
        cone(x+.24f,.54f,z+.065f,.045f,.14f,0xF4B78B,m);
        for(int j=-1;j<=1;j+=2){
            boxMotion(x-.11f,.25f,z+j*.12f,.07f,.18f,.07f,0x8C594B,m);
            boxMotion(x+.11f,.25f,z+j*.12f,.07f,.18f,.07f,0x8C594B,m);
        }
        cone(x-.20f,.42f,z,.13f,.42f,0xE79A55,m);
    }
    void deer(float x,float z){
        final float m=5f;
        sphere(x,.62f,z,.32f,0xC39365,m);
        sphere(x+.22f,.87f,z,.14f,0xCBA276,m);
        for(int i=-1;i<=1;i+=2){
            boxMotion(x-.17f,.37f,z+i*.14f,.08f,.40f,.07f,0x745B49,m);
            boxMotion(x+.15f,.37f,z+i*.14f,.08f,.40f,.07f,0x745B49,m);
            cone(x+.18f,1.03f,z+i*.09f,.055f,.27f,0x88694F,m);
        }
    }
    void rock(float x,float z,float radius,int color){
        float[] peak=pt(x,.19f+radius*.87f,z);int sides=7;
        for(int j=0;j<sides;j++){
            float a=(float)(2*Math.PI*j/sides),b=(float)(2*Math.PI*(j+1)/sides);
            tri(pt(x+(float)Math.cos(a)*radius,.15f,z+(float)Math.sin(a)*radius*.8f),
                pt(x+(float)Math.cos(b)*radius,.15f,z+(float)Math.sin(b)*radius*.8f),
                peak,blend(color,0xD8EADE,(j%4)*.06f),0);
        }
    }
    private void cone(float x,float baseY,float z,float radius,float height,int color,float motion){
        int sides=10;float[] tip=pt(x,baseY+height,z);
        for(int j=0;j<sides;j++){
            float t=(float)(j*2*Math.PI/sides),u=(float)((j+1)*2*Math.PI/sides);
            tri(pt(x+(float)Math.cos(t)*radius,baseY,z+(float)Math.sin(t)*radius),
                pt(x+(float)Math.cos(u)*radius,baseY,z+(float)Math.sin(u)*radius),tip,
                blend(color,0x184F47,(j%5)*.045f),motion);
        }
    }
    private void sphere(float x,float y,float z,float rad,int color,float motion){
        int segments=9,rings=5;
        for(int r=0;r<rings;r++){
            float a=(float)(-Math.PI/2+Math.PI*r/rings),b=(float)(-Math.PI/2+Math.PI*(r+1)/rings);
            for(int j=0;j<segments;j++){
                float t=(float)(j*2*Math.PI/segments),u=(float)((j+1)*2*Math.PI/segments);
                float[] p0=pt(x+rad*(float)(Math.cos(a)*Math.cos(t)),y+rad*(float)Math.sin(a),z+rad*(float)(Math.cos(a)*Math.sin(t)));
                float[] p1=pt(x+rad*(float)(Math.cos(a)*Math.cos(u)),y+rad*(float)Math.sin(a),z+rad*(float)(Math.cos(a)*Math.sin(u)));
                float[] p2=pt(x+rad*(float)(Math.cos(b)*Math.cos(u)),y+rad*(float)Math.sin(b),z+rad*(float)(Math.cos(b)*Math.sin(u)));
                float[] p3=pt(x+rad*(float)(Math.cos(b)*Math.cos(t)),y+rad*(float)Math.sin(b),z+rad*(float)(Math.cos(b)*Math.sin(t)));
                int shade=blend(color,0xFAFFFF,(r+j%4)*.024f);
                quad(p0,p1,p2,p3,shade,motion);
            }
        }
    }
    void tree(float x,float z,float height,int type,float growFlag){
        final int savedMaterial=materialHint;
        materialHint=3;
        // When growFlag = 4, the GPU animates the most recently planted tree from seed to full height.
        float motion=growFlag>3?4f:1f;
        float trunk=height*.64f,rad=height*.085f;
        // A small contact shadow grounds each tree visually.
        disc(x,.163f,z,height*.29f,height*.17f,0x3C7B65,0x4A8D71,0);
        box(x,.16f+trunk*.48f,z,rad,trunk,rad,0x87674E);
        int[] colors={0x60C78A,0x2D9B8D,0xF3B1C5,0xF3AD65,0xA1DA8C,
            0x55BF9D,0x3687A4,0xA5E1A2,0xB69CE8,0x69C9C0};
        int col=colors[Math.floorMod(type,colors.length)];
        float y=.18f+trunk;
        materialHint=type==2?4:13;
        if(type==1||type==6){
            for(int i=0;i<3;i++)cone(x,y+height*.08f+i*height*.29f,z,height*(.37f-i*.065f),height*.65f,col,motion);
        } else if(type==7){
            for(int i=-1;i<=1;i++)sphere(x+i*height*.18f,y+height*.27f,z,height*.18f,col,motion);
        } else if(type==9){
            for(int i=0;i<5;i++){
                float a=i*(float)Math.PI*2/5;
                sphere(x+(float)Math.cos(a)*height*.21f,y+height*.22f+(float)Math.sin(a)*height*.05f,
                    z+(float)Math.sin(a)*height*.21f,height*.25f,col,motion);
            }
        } else {
            sphere(x,y+height*.24f,z,height*.38f,col,motion);
            sphere(x-height*.22f,y+height*.11f,z,height*.27f,blend(col,0xFAF6B5,.12f),motion);
            sphere(x+height*.25f,y+height*.12f,z,height*.27f,col,motion);
            if(type==2||type==8){
                for(int i=0;i<14;i++){
                    float a=(float)(i*2.4),r=height*(.16f+(i%3)*.06f);
                    sphere(x+(float)Math.cos(a)*r,y+height*.24f+(float)Math.sin(a*2)*.12f,
                        z+(float)Math.sin(a)*r,height*.045f,type==2?0xFFDAE6:0xEAD5FE,motion);
                }
            }
        }
        // Smaller crowns, forked branches, and individual foliage clusters
        // make trees read as natural canopies instead of one polygonal ball.
        if(type!=1 && type!=6 && type!=7){
            final int blossom=type==2?0xE9B8C9:type==3?0xD3A47C:type==8?0xB6C7C0:0x5D9971;
            for(int k=0;k<6;k++){
                float angle=k*2.39996323f;
                float ring=height*(.19f+(k%4)*.052f);
                float bx=x+(float)Math.cos(angle)*ring,bz=z+(float)Math.sin(angle)*ring;
                float by=y+height*(.13f+(k%5)*.071f);
                sphere(bx,by,bz,height*(.092f+(k%3)*.018f),blend(blossom,0xE6E6C8,(k%4)*.10f),motion);
            }
        }
        materialHint=savedMaterial;
    }
    void tuft(float x,float z,float size,boolean flower){
        int green=flower?0x479771:0x448F64;
        tri(pt(x-size,.17f,z),pt(x,.17f+size*1.45f,z),pt(x+size,.17f,z),green,1);
        tri(pt(x,.17f,z-size),pt(x,.17f+size*1.23f,z),pt(x,.17f,z+size),0x63B986,1);
        if(flower){int color=random.nextBoolean()?0xFFCF8B:0xF4A7D1;
            sphere(x,.17f+size*1.4f,z,size*.23f,color,1);}
    }
    void butterfly(float x,float y,float z,int color){
        float s=.11f;
        tri(pt(x,y,z),pt(x-s,y+s*.4f,z-.05f),pt(x-s*.95f,y+s*.83f,z+.04f),color,3);
        tri(pt(x,y,z),pt(x+s,y+s*.4f,z-.05f),pt(x+s*.95f,y+s*.83f,z+.04f),color,3);
    }
    /** New self-contained realm renderer. Existing IslandMesh.make() stays untouched for
     * old save/export compatibility; only the new campaign uses this mesh path.
     * Geometry is deliberately authored differently for every architectural tradition.
     */
    static IslandMesh makeRealm(int realm,int stage){return makeRealm(realm,stage,0);}
    static IslandMesh makeRealm(int realm,int stage,int decorations){
        if(realm<0||realm>=RealmCatalog.COUNT||stage<0||stage>RealmCatalog.STAGES)
            throw new IllegalArgumentException("Invalid realm or stage");
        IslandMesh mesh=new IslandMesh(0xAC91L+realm*211L+stage*3L,Math.min(realm,3),Collections.<String>emptySet());
        mesh.buildRealm(realm,stage);
        if(stage>=3)mesh.realmDecor(realm,decorations);
        return mesh;
    }
    private static final int[][] REALM_PALETTES={
        {0x81BFAA,0x456C78,0xE8DFCF,0x80D4CE,0xF4B9D0}, // Japan
        {0xCDA26C,0x9B6B51,0xF1CF9C,0xE7AB67,0xB7DCB0}, // Mexico
        {0x84BFAA,0x3E797B,0xD8E5C7,0xDCC474,0xDD8A82}, // China
        {0xCBA879,0x926856,0xF2D5A8,0x65BAC0,0xF4C37C}, // Chola
        {0x78B490,0x356B5D,0xB5CAA1,0x55BBA0,0xE3CD89}, // Emerald jungle
        {0xAFC9C8,0x518B91,0xF5DCE7,0x89E3E6,0xF2ADD9}, // Lotus
        {0x9AA7C4,0x525F91,0xE5DEF4,0x76BDDA,0xEDACF4}, // Arcane
        {0x8981A7,0x49476E,0xD6CCE4,0x8CABB9,0xF2DEAE}, // Labyrinth
        {0x9DB7CE,0x4C728B,0xDBEAF1,0x83DFEE,0xFFE5AF}, // Sky
        {0x98AEC8,0x466A8E,0xDDECF5,0x63E9EB,0xF6DBAC}, // Skyglass city
        {0xA69ACB,0x675C9A,0xE8DFF8,0x91BCEC,0xF7CD93}, // Astral bazaar
        {0x9183B3,0x403867,0xD6C7F0,0xA2C7F5,0xF3DCB0}, // Infinity
        {0xC6B487,0x506A78,0xF4DCAD,0x7CBAD0,0xE6C86F}  // Aether Crown
    };
    private void buildRealm(int realm,int stage){
        int[] pal=REALM_PALETTES[realm];
        materialHint=6;
        // Smooth tiered land, cleaned shore and suspended bedrock. No random rubble.
        int seg=88;
        for(int i=0;i<seg;i++){
            float a=(float)(2*Math.PI*i/seg),b=(float)(2*Math.PI*(i+1)/seg);
            float x0=(float)Math.cos(a),z0=(float)Math.sin(a),x1=(float)Math.cos(b),z1=(float)Math.sin(b);
            float wobble0=1f+.070f*(float)Math.sin(a*5)+.027f*(float)Math.sin(a*13),
                  wobble1=1f+.070f*(float)Math.sin(b*5)+.027f*(float)Math.sin(b*13);
            float[] aa=pt(x0*2.9f*wobble0,.15f,z0*2.48f*wobble0);
            float[] bb=pt(x1*2.9f*wobble1,.15f,z1*2.48f*wobble1);
            float[] cc=pt(x1*(2.73f+.14f*(float)Math.sin(b*11)),-.36f,z1*2.32f),
                dd=pt(x0*(2.73f+.14f*(float)Math.sin(a*11)),-.36f,z0*2.32f);
            float[] ee=pt(x1*1.93f,-1.49f,z1*1.71f),ff=pt(x0*1.93f,-1.49f,z0*1.71f);
            quad(aa,bb,cc,dd,blend(pal[1],0x132932,(i%8)*.025f),0);
            quad(dd,cc,ee,ff,blend(pal[1],0x101D39,.36f+(i%6)*.04f),0);
            tri(ff,ee,pt(0,-2.0f,0),blend(pal[1],0x14152A,.73f),0);
            materialHint=5;
            tri(pt(0,.16f,0),bb,aa,blend(pal[0],pal[2],.10f+(i%9)*.025f),0);
            materialHint=6;
            // Edge gilding: a luminous rim around each floating world.
            quad(pt(x0*2.86f,.18f,z0*2.44f),pt(x1*2.86f,.18f,z1*2.44f),bb,aa,
                 blend(pal[3],0xFFF2C4,.35f),0);
        }
        materialHint=(realm==1||realm==3||realm==4)?8:1;
        // Foundation courtyard terraces, before the first landmark can be built.
        disc(0,.174f,.05f,1.36f,1.24f,blend(pal[2],0xD1C5BA,.37f),pal[2],0);
        for(int i=0;i<24;i++){
            float theta=i*(float)Math.PI/12;
            float x=(float)Math.cos(theta)*1.35f,z=.05f+(float)Math.sin(theta)*1.21f;
            box(x,.205f,z,.11f,.07f,.11f,blend(pal[3],0xFFF7DB,.32f));
        }
        if(stage>=1){
            // Handbuilt stone promenades, perimeter steps and gateways.
            for(int k=0;k<13;k++){
                float z=-2.05f+k*.28f;
                box(0,.210f,z,.72f,.05f,.24f,blend(pal[2],0xE5D0B1,.29f));
                if(k%3==0){box(-.40f,.26f,z,.06f,.12f,.12f,pal[3]);box(.40f,.26f,z,.06f,.12f,.12f,pal[3]);}
            }
            for(int side=-1;side<=1;side+=2){
                box(side*2.02f,.58f,1.06f,.18f,.79f,.20f,pal[2]);
                box(side*2.02f,.58f,-1.04f,.18f,.79f,.20f,pal[2]);
                box(side*2.02f,.99f,.02f,.28f,.12f,2.39f,pal[3]);
            }
        }
        if(stage>=2){
            materialHint=7;
            // Layered rippling teal lagoons and a live stream. GPU moves every water vertex.
            for(int shore=0;shore<2;shore++){
                float cx=shore==0?-1.68f:1.62f,cz=shore==0?-.80f:.91f;
                disc(cx,.197f,cz,.73f,.65f,0x146F94,pal[3],-2);
                disc(cx,.200f,cz,.56f,.48f,0x267FAD,0x70E5D9,-2);
                for(int ring=0;ring<15;ring++){
                    float angle=ring*2.399963f;
                    float x=cx+(float)Math.cos(angle)*(.22f+.12f*(ring%3));
                    float z=cz+(float)Math.sin(angle)*(.19f+.11f*(ring%3));
                    sphere(x,.222f,z,.028f,0xD2FAF1,-2);
                }
            }
            for(int piece=0;piece<12;piece++){
                float zz=-1.45f+piece*.26f;
                float xx=(float)Math.sin(piece*.43)*.36f+1.02f;
                quad(pt(xx-.08f,.207f,zz),pt(xx+.08f,.207f,zz),
                     pt(xx+.17f,.207f,zz+.27f),pt(xx-.12f,.207f,zz+.27f),0x4CCCD8,-2);
            }
            // Water cascading over the far edge; wave motion never freezes unless Reduce Motion is on.
            for(int i=0;i<11;i++){
                float x=.75f+i*.062f;
                quad(pt(x,.12f,2.19f),pt(x+.05f,.12f,2.19f),
                     pt(x+.07f,-1.05f,2.15f),pt(x+.02f,-1.05f,2.15f),i%2==0?0x75E8E7:0x2C91BD,-2);
            }
        }
        materialHint=13;
        if(stage>=3){
            // Moving landscape: dense gardens, blossoms and lantern bushes.
            for(int i=0;i<65;i++){
                float a=i*2.399963f,rad=1.45f+(i%7)*.16f;
                float x=(float)Math.cos(a)*rad,z=(float)Math.sin(a)*rad*.79f;
                if(Math.abs(x)<.45f && z>.1f)continue;
                if(i%5==0){
                    if(realm==1||realm==3||realm==4)palm(x,z,.72f+(i%3)*.12f);
                    else if(realm==2)bamboo(x,z,.73f+(i%3)*.12f);
                    else tree(x,z,.73f+(i%3)*.14f,realm==0?2:realm==4?7:8,0);
                }else tuft(x,z,.07f+(i%4)*.023f,true);
            }
            if(realm==5){for(int i=0;i<23;i++){
                float a=i*2.4f;
                lotus((float)Math.cos(a)*1.8f,(float)Math.sin(a)*1.4f,.10f,i%3==0?0xFFD2E6:0xECA7D6);
            }}
        }
        materialHint=(realm==1||realm==3||realm==4)?8:1;
        if(stage>=4){
            // Residents arrive: districts with individual buildings, alleys and glowing windows.
            for(int i=0;i<4;i++){
                float angle=(float)(i*Math.PI/2+.39);
                float x=(float)Math.cos(angle)*1.85f,z=(float)Math.sin(angle)*1.59f;
                residentialCluster(x,z,.58f,realm,pal,i);
            }
        }
        materialHint=(realm==1||realm==3||realm==4)?8:1;
        if(stage>=5){
            // Twelve signature landmarks, distinct silhouettes and architectural detail.
            switch(realm){
                case 0:pagoda(0,-.18f,1.13f,0xE7D3C0,0xB6455D);break;
                case 1:mexicanCitadel(0,-.15f,1.10f);break;
                case 2:jadePagoda(0,-.16f,1.12f);break;
                case 3:gopuram(0,-.18f,1.19f);break;
                case 4:emeraldZiggurat(0,-.20f,1.10f);break;
                case 5:lotusPalace(0,-.20f,1.2f);break;
                case 6:arcaneAcademy(0,-.16f,1.08f);break;
                case 7:moonPalace(0,-.20f,1.2f);break;
                case 8:skyCastle(0,-.18f,1.12f);break;
                case 9:skyglassCity(0,-.18f,1.06f);break;
                case 10:astralBazaar(0,-.18f,1.06f);break;
                case 11:infinityPalace(0,-.16f,1.05f);break;
                case 12:aetherSkyPalace(0,-.18f,1.15f);break;
            }
        }
        if(stage>=6){
            for(int i=0;i<18;i++){
                float a=i*2.399963f;
                float x=(float)Math.cos(a)*2.12f,z=(float)Math.sin(a)*1.91f;
                lantern(x,z,pal[4]);
            }
            for(int i=0;i<20;i++){
                float angle=i*2.39f;
                float x=(float)Math.cos(angle)*1.95f,z=(float)Math.sin(angle)*1.74f;
                sphere(x,1.09f+(i%4)*.23f,z,.035f,i%2==0?0xFFF3C6:0xA5F9F1,3);
            }
        }
        if(stage>=10){
            // Royal precinct: five ornate subsidiary landmarks around the capital.
            for(int i=0;i<5;i++){
                float a=i*1.256637f;
                float x=(float)Math.cos(a)*1.68f,z=(float)Math.sin(a)*1.42f;
                switch(realm){
                    case 0:pagoda(x,z,.43f,0xEDE6D5,0xC45679);break;
                    case 1:hacienda(x,z,.54f);break;
                    case 2:jadePagoda(x,z,.48f);break;
                    case 3:gopuram(x,z,.42f);break;
                    case 4:emeraldZiggurat(x,z,.44f);break;
                    case 5:lotusPalace(x,z,.44f);break;
                    case 6:arcaneAcademy(x,z,.41f);break;
                    case 7:moonPalace(x,z,.43f);break;
                    case 8:skyCastle(x,z,.42f);break;
                    case 9:skyglassCity(x,z,.39f);break;
                    case 10:astralBazaar(x,z,.43f);break;
                    case 11:infinityPalace(x,z,.38f);break;
                    case 12:aetherSkyPalace(x,z,.38f);break;
                }
            }
        }
        // Floating islands and animated cloud clusters are distinct in the celestial late game.
        if(realm>=7 && stage>=4){
            for(int i=0;i<5;i++){
                float a=i*1.256637f;
                float x=(float)Math.cos(a)*3.45f,z=(float)Math.sin(a)*2.9f;
                cone(x,-.22f,z,.43f,.66f,0x35455F,0);
                disc(x,.46f,z,.45f,.43f,pal[0],pal[3],0);
                if(stage>=4)pagoda(x,z,.30f,pal[2],pal[4]);
            }
        }
        // Skybridges + layered satellite neighborhoods give a multi-district city view.
        if(stage>=7){
            for(int i=0;i<2;i++)buildSatellite(realm,pal,i,stage);
        }
        if(stage>=8){
            for(int i=2;i<4;i++)buildSatellite(realm,pal,i,stage);
            for(int i=0;i<12;i++){
                float a=(float)(i*2*Math.PI/12),x=(float)Math.cos(a)*2.38f,z=(float)Math.sin(a)*2.08f;
                if(i%3==0)residentialCluster(x,z,.34f,realm,pal,i);
                else lantern(x,z,pal[4]);
            }
        }
        if(stage>=9){
            // Visible fortifications, entry gateways, and a skyline of watch towers.
            for(int i=0;i<12;i++){
                float a=(float)(2*Math.PI*i/12),x=(float)Math.cos(a)*2.34f,z=(float)Math.sin(a)*2.05f;
                box(x,.54f,z,.19f,.66f,.19f,pal[2]);
                cone(x,.88f,z,.17f,.35f,pal[1],0);
                sphere(x,1.24f,z,.045f,pal[4],6f);
            }
        }
        if(stage>=11){
            for(int i=4;i<8;i++)buildSatellite(realm,pal,i,stage);
            for(int i=0;i<14;i++){
                float a=i*2.399f,x=(float)Math.cos(a)*1.51f,z=(float)Math.sin(a)*1.25f;
                sphere(x,1.38f+(i%4)*.24f,z,.045f,pal[4],6f);
            }
            // Top-tier crown monument and slowly hovering runestones.
            cone(0,2.9f,-.18f,.21f,.86f,pal[4],0);
            sphere(0,3.85f,-.18f,.17f,pal[3],6f);
        }
        if(stage>=12){
            // The final district completes an illuminated victory ring and royal avenue.
            for(int i=0;i<16;i++){
                float a=(float)(i*2*Math.PI/16),rr=2.62f;
                float x=(float)Math.cos(a)*rr,z=(float)Math.sin(a)*rr*.86f;
                box(x,.38f,z,.09f,.42f,.09f,blend(pal[2],0xFFFFFF,.18f));
                sphere(x,.72f,z,.082f,i%2==0?pal[4]:0xBAFCF5,6);
            }
            for(int i=0;i<6;i++){
                float a=(float)(i*2*Math.PI/6),rr=1.95f;
                float x=(float)Math.cos(a)*rr,z=(float)Math.sin(a)*rr*.82f;
                box(x,.42f,z,.12f,.49f,.12f,pal[2]);
                cone(x,.67f,z,.14f,.31f,pal[4],0);
                sphere(x,1.03f,z,.10f,0xFFF4D6,6);
            }
            disc(0,.196f,-.18f,.43f,.35f,blend(pal[3],0x8EF0DA,.38f),pal[4],-2);
        }
        materialHint=15;
        for(int i=0;i<7;i++){
            float x=-3.25f+i*1.12f,z=-3.02f+(i%2)*.55f;
            sphere(x,2.35f+(i%3)*.20f,z,.42f,0xF2F4EB,3);
            sphere(x+.24f,2.31f+(i%3)*.20f,z,.31f,0xCEDFE8,3);
        }
    }
    /** Districts are miniature navigable city blocks rather than interchangeable cubes.
     * Windows, colonnades, roof tiers and plaza paving add visual scale and depth.
     */
    private void residentialCluster(float x,float z,float scale,int realm,int[] pal,int seed){
        disc(x,.197f,z,scale*.93f,scale*.76f,blend(pal[2],0xB9A88E,.40f),pal[2],0);
        for(int i=0;i<4;i++){
            float a=(float)(i*Math.PI/2+.43),bx=x+(float)Math.cos(a)*scale*.44f,
                bz=z+(float)Math.sin(a)*scale*.41f;
            float h=scale*(.54f+((i+seed)%3)*.20f);
            int stone=blend(pal[2],pal[0],.13f+i*.13f);
            box(bx,.22f+h*.5f,bz,scale*.33f,h,scale*.29f,stone);
            for(int floor=0;floor<3;floor++){
                float yy=.29f+h*(floor+.31f)/3f;
                box(bx,yy,bz+scale*.154f,scale*.115f,scale*.090f,scale*.013f,
                    floor%2==0?0xF8DA9E:pal[3]);
                box(bx+scale*.174f,yy,bz,scale*.013f,scale*.078f,scale*.104f,pal[3]);
            }
            cone(bx,.22f+h,bz,scale*.255f,scale*.28f,
                realm==0?0xA5475D:realm==1?0xA95C47:pal[1],0);
            box(bx,.22f+h*.48f,bz+scale*.167f,scale*.40f,scale*.05f,scale*.043f,pal[3]);
        }
        lantern(x,z,pal[4]);
        for(int j=0;j<6;j++){
            float a=(float)(j*Math.PI/3);
            sphere(x+(float)Math.cos(a)*scale*.76f,.27f,z+(float)Math.sin(a)*scale*.70f,
                scale*.065f,realm%2==0?0x8BD9A2:0xA1C3A1,1);
        }
    }
    /** A curved, pillared causeway reaches each newly restored satellite city quarter. */
    private void elevatedBridge(float x,float z,int[] pal){
        float len=(float)Math.hypot(x,z),dx=x/len,dz=z/len,px=-dz,pz=dx;
        int pieces=16;float half=.14f;
        for(int i=0;i<pieces;i++){
            float t0=.49f+i*(len-.83f)/pieces,t1=.49f+(i+1)*(len-.83f)/pieces;
            float y=.26f+.08f*(float)Math.sin(Math.PI*(i+.5f)/pieces);
            quad(pt(dx*t0+px*half,y,dz*t0+pz*half),pt(dx*t1+px*half,y,dz*t1+pz*half),
                 pt(dx*t1-px*half,y,dz*t1-pz*half),pt(dx*t0-px*half,y,dz*t0-pz*half),pal[2],0);
            if(i%2==0)for(int side=-1;side<=1;side+=2){
                float cx=dx*t0+px*side*.19f,cz=dz*t0+pz*side*.19f;
                box(cx,y+.18f,cz,.045f,.36f,.045f,pal[2]);
                sphere(cx,y+.40f,cz,.042f,pal[4],6f);
            }
        }
    }
    private void buildSatellite(int realm,int[] pal,int island,int stage){
        float a=(float)((island*2.399963f)+.2),radius=3.55f+((island%2)*.38f);
        float x=(float)Math.cos(a)*radius,z=(float)Math.sin(a)*radius*.83f;
        float scale=.60f+(island%3)*.055f;
        // Platform is three-dimensional, with carved cliff supports and a glowing lake rim.
        disc(x,.22f,z,scale*.95f,scale*.79f,pal[0],pal[3],0);
        cone(x,-.91f,z,scale*.93f,1.10f,blend(pal[1],0x263346,.55f),0);
        for(int i=0;i<20;i++){
            float t=(float)(2*Math.PI*i/20),u=(float)(2*Math.PI*(i+1)/20);
            quad(pt(x+(float)Math.cos(t)*scale*.94f,.25f,z+(float)Math.sin(t)*scale*.78f),
                pt(x+(float)Math.cos(u)*scale*.94f,.25f,z+(float)Math.sin(u)*scale*.78f),
                pt(x+(float)Math.cos(u)*scale*.94f,.15f,z+(float)Math.sin(u)*scale*.78f),
                pt(x+(float)Math.cos(t)*scale*.94f,.15f,z+(float)Math.sin(t)*scale*.78f),pal[3],0);
        }
        elevatedBridge(x,z,pal);
        residentialCluster(x,z,scale*.87f,realm,pal,island);
        if(stage>=10){
            switch(realm){
                case 0:case 2:pagoda(x,z,.43f,pal[2],pal[1]);break;
                case 1:case 4:emeraldZiggurat(x,z,.36f);break;
                case 3:gopuram(x,z,.39f);break;
                case 5:lotusPalace(x,z,.36f);break;
                case 6:case 10:arcaneAcademy(x,z,.35f);break;
                case 7:moonPalace(x,z,.33f);break;
                case 8:case 9:skyglassCity(x,z,.33f);break;
                default:infinityPalace(x,z,.32f);break;
            }
        }
        // An actual falling waterfall, not a static turquoise block.
        for(int j=0;j<11;j++){
            float xx=x-scale*.30f+j*scale*.06f,zz=z+scale*.75f;
            quad(pt(xx,.21f,zz),pt(xx+scale*.05f,.21f,zz),
                 pt(xx+scale*.10f,-.85f,zz+.12f),pt(xx+scale*.05f,-.85f,zz+.12f),
                 j%3==0?0xB8F0EF:0x46B9DC,-2);
        }
        for(int i=0;i<8;i++){
            float t=(float)i*2.4f;
            sphere(x+(float)Math.cos(t)*scale*.67f,.46f+(i%3)*.15f,
                z+(float)Math.sin(t)*scale*.53f,.035f,pal[4],6f);
        }
    }
    private void emeraldZiggurat(float x,float z,float s){
        // Mesoamerican-inspired fantasy jungle ruin, waterfall gutters and hanging foliage.
        for(int i=0;i<7;i++){
            float w=s*(1.85f-i*.22f),y=.22f+i*s*.19f;
            box(x,y,z,w,s*.19f,w*.83f,i%2==0?0xA1A27A:0x687F60);
            for(int k=-2;k<=2;k++){
                float px=x+k*w*.20f,pz=z+w*.43f;
                box(px,y+s*.095f,pz,s*.047f,s*.09f,s*.045f,0xD1C79A);
            }
        }
        box(x,.32f+s*1.30f,z,s*.48f,s*.30f,s*.49f,0xAFAD82);
        for(int i=-1;i<=1;i+=2){
            box(x+i*s*.63f,.36f,z+s*.23f,s*.12f,s*.76f,s*.13f,0x527C66);
            for(int v=0;v<5;v++)sphere(x+i*s*.64f,.72f-v*.11f,z+s*.22f,.075f,0x5CA273,1);
        }
        // Water running down the temple steps.
        for(int i=0;i<9;i++){
            float fx=x+s*.56f+i*s*.02f;
            quad(pt(fx,.18f+s*.98f,z+s*.19f),pt(fx+s*.018f,.18f+s*.98f,z+s*.19f),
                pt(fx+s*.07f,.17f,z+s*.75f),pt(fx+s*.046f,.17f,z+s*.75f),0x7FD8D6,-2);
        }
    }
    private void arcaneAcademy(float x,float z,float s){
        box(x,.26f,z,s*1.9f,s*.18f,s*1.42f,0x8996B9);
        for(int i=-1;i<=1;i++){
            float tx=x+i*s*.65f;
            box(tx,.29f+s*.65f,z,s*.34f,s*1.21f,s*.35f,i==0?0xD2C9EC:0xB1B0DB);
            for(int w=0;w<5;w++){
                float y=.29f+s*(.30f+w*.20f);
                box(tx,y,z+s*.187f,s*.10f,s*.11f,s*.025f,0x85E4E9);
            }
            cone(tx,.30f+s*1.26f,z,s*.27f,s*.79f,i==0?0x735A9D:0x5975AD,0);
            sphere(tx,.32f+s*2.07f,z,s*.09f,0xB8F2FC,6);
        }
        for(int side=-1;side<=1;side+=2){
            box(x+side*s*.96f,.58f,z,s*.15f,s*.70f,s*.14f,0xC2BAE0);
            sphere(x+side*s*.95f,1.03f,z,s*.14f,0xC9A9FE,6);
        }
        for(int i=0;i<24;i++){
            float a=(float)(i*2*Math.PI/24),r=s*.91f;
            sphere(x+(float)Math.cos(a)*r,.61f+(i%4)*.09f,z+(float)Math.sin(a)*r*.67f,
                s*.032f,i%2==0?0x9CF4F4:0xF6C8FF,6);
        }
    }
    private void skyglassCity(float x,float z,float s){
        box(x,.24f,z,s*1.97f,s*.19f,s*1.69f,0x677F9A);
        for(int i=0;i<7;i++){
            float a=i*2.39996f,x0=x+(float)Math.cos(a)*s*.72f,z0=z+(float)Math.sin(a)*s*.63f;
            float h=s*(1.12f+(i%4)*.36f),w=s*(.22f+(i%2)*.05f);
            box(x0,.29f+h*.50f,z0,w,h,w,0x95BED4);
            for(int floor=0;floor<7;floor++){
                float yy=.40f+h*(floor+.25f)/7f;
                box(x0,yy,z0+w*.54f,w*.64f,s*.045f,s*.02f,0x91EFF2);
            }
            cone(x0,.32f+h,z0,w*.78f,h*.31f,0x587DAD,0);
            sphere(x0,.32f+h*1.34f,z0,s*.045f,0xD9FCFF,6);
        }
        box(x,.51f+s*.89f,z,s*.56f,s*1.70f,s*.49f,0xD7EBEC);
        cone(x,.52f+s*1.74f,z,s*.36f,s*.81f,0x6D96B3,0);
        sphere(x,.55f+s*2.56f,z,s*.12f,0xA2FBFF,6);
    }
    private void astralBazaar(float x,float z,float s){
        disc(x,.23f,z,s*.91f,s*.76f,0x8B75B5,0xB6A5DE,0);
        for(int i=0;i<6;i++){
            float a=i*(float)(2*Math.PI/6),px=x+(float)Math.cos(a)*s*.65f,
                pz=z+(float)Math.sin(a)*s*.55f;
            box(px,.40f,pz,s*.25f,s*.36f,s*.25f,0xDCC1C5);
            cone(px,.60f,pz,s*.20f,s*.29f,i%2==0?0x7A5BAE:0xBD88AF,0);
            box(px,.30f,pz+s*.15f,s*.14f,s*.13f,s*.028f,0xEAD5A3);
            sphere(px,.94f,pz,s*.08f,0xACDAFF,6);
        }
        box(x,.54f,z,s*.27f,s*.80f,s*.27f,0xE4DBF6);
        cone(x,.95f,z,s*.17f,s*.53f,0x7F6BAA,0);
        sphere(x,1.49f,z,s*.18f,0xDDBAFF,6);
        for(int i=0;i<20;i++){
            float a=i*2.39996f,rr=s*(.28f+(i%3)*.16f);
            sphere(x+(float)Math.cos(a)*rr,.82f+(i%4)*.19f,z+(float)Math.sin(a)*rr,
                s*.026f,i%2==0?0xD3EFFF:0xFFDFAE,6);
        }
    }
    /** Optional user-removable decorations. Fixed clear pads avoid accidental overlaps. */
    private void palm(float x,float z,float height){
        for(int layer=0;layer<5;layer++){
            float y=.16f+height*.12f+layer*height*.16f;
            box(x+(layer*layer)*.006f,y,z,.09f,height*.19f,.09f,0xA17E54);
        }
        for(int leaf=0;leaf<9;leaf++){
            float a=(float)(leaf*2*Math.PI/9),ca=(float)Math.cos(a),sa=(float)Math.sin(a);
            tri(pt(x,.22f+height,z),
                pt(x+ca*.25f-sa*.055f,.27f+height*.96f,z+sa*.25f+ca*.055f),
                pt(x+ca*.57f,.23f+height*.75f,z+sa*.57f),0x4BA18B,1);
        }
    }
    private void bamboo(float x,float z,float h){
        for(int stalk=-1;stalk<=1;stalk++){
            float xx=x+stalk*.085f;
            box(xx,.17f+h*.47f,z,.035f,h*.94f,.035f,0x7CA886);
            for(int node=0;node<5;node++){
                float y=.20f+node*h*.18f;
                box(xx,y,z,.057f,.017f,.055f,0xC3D5A3);
                tri(pt(xx,y,z),pt(xx-.25f,y+.06f,z-.04f),pt(xx-.15f,y+.17f,z),0x5B9685,1);
                tri(pt(xx,y,z),pt(xx+.25f,y+.06f,z+.04f),pt(xx+.15f,y+.17f,z),0x4F847B,1);
            }
        }
    }
    /** Emergency OpenGL fallback for the 13th realm. The full authored model is
     * in worlds/aether/aether_master.glb; this prevents a blank scene on phones
     * where Filament fails to initialize. */
    private void aetherSkyPalace(float x,float z,float s){
        disc(x,.20f,z,s*1.05f,s*.83f,0xCEBD89,0x5B9EA7,0);
        box(x,.45f+s*.30f,z,s*1.6f,s*.55f,s*1.26f,0xE9DCB1);
        for(int j=0;j<4;j++){
            float a=j*(float)Math.PI/2;
            float px=x+(float)Math.cos(a)*s*.67f;
            float pz=z+(float)Math.sin(a)*s*.55f;
            box(px,.48f+s*.62f,pz,s*.19f,s*1.06f,s*.19f,0x9BC5C0);
            cone(px,.48f+s*1.18f,pz,s*.24f,s*.40f,0xD0AB51,0);
            sphere(px,.51f+s*1.60f,pz,s*.07f,0xFFE3A3,6);
        }
        sphere(x,.55f+s*1.18f,z,s*.43f,0xD9A954,0);
        for(int j=0;j<30;j++){
            float a=(float)(j*Math.PI*2/30);
            float rx=x+s*.89f*(float)Math.cos(a);
            float yy=.64f+s*(1.8f+.69f*(float)Math.sin(a));
            float zz=z+s*.04f;
            sphere(rx,yy,zz,s*.039f,0xF6D08A,6);
        }
        for(int i=-1;i<=1;i++){
            box(x+i*s*.58f,.35f,z+s*.55f,s*.36f,s*.34f,s*.13f,0xB5844D);
            sphere(x+i*s*.58f,.55f,z+s*.55f,s*.18f,0x8DBDC4,6);
        }
    }
    private void realmDecor(int realm,int decorations){
        int[] pal=REALM_PALETTES[realm];
        if((decorations&1)!=0){ // tree grove on clear west terrace
            for(int i=0;i<7;i++){
                float angle=i*2.399963f;
                tree(-1.58f+(float)Math.cos(angle)*.34f,-.92f+(float)Math.sin(angle)*.37f,
                    .61f+(i%3)*.12f,realm%2==0?2:3,0);
            }
        }
        if((decorations&2)!=0){
            for(int i=0;i<8;i++)lantern(-2.1f+i*.56f,-1.87f,pal[4]);
        }
        if((decorations&4)!=0){
            float x=1.52f,z=-1.04f;
            for(int side=-1;side<=1;side+=2)for(int front=-1;front<=1;front+=2){
                box(x+side*.28f,.43f,z+front*.22f,.08f,.55f,.08f,pal[2]);
            }
            box(x,.76f,z,.75f,.13f,.65f,pal[3]);
            cone(x,.82f,z,.64f,.37f,pal[4],0);
        }
        if((decorations&8)!=0){
            for(int i=0;i<12;i++){
                float angle=i*2.4f;
                float x=-1.38f+(float)Math.cos(angle)*.43f,z=.86f+(float)Math.sin(angle)*.28f;
                lotus(x,z,.085f,pal[4]);
            }
        }
        if((decorations&16)!=0){
            disc(1.55f,.212f,.72f,.42f,.34f,0x2E82A0,0x8DE8E8,-2);
            box(1.55f,.26f,.72f,.20f,.20f,.20f,pal[2]);
            sphere(1.55f,.54f,.72f,.08f,0xD0F9F7,-2);
            for(int i=0;i<8;i++){
                float a=(float)(i*Math.PI/4);
                sphere(1.55f+(float)Math.cos(a)*.25f,.26f,
                    .72f+(float)Math.sin(a)*.23f,.034f,pal[4],-2);
            }
        }
        if((decorations&32)!=0){
            for(int i=0;i<10;i++){
                float x=-2.16f+i*.46f;
                box(x,.53f,-1.82f,.025f,.55f,.025f,pal[2]);
                boxMotion(x+.08f,.71f,-1.82f,.17f,.16f,.025f,i%2==0?pal[4]:pal[3],1);
            }
        }
        if((decorations&64)!=0){
            float x=1.7f,z=.15f;
            for(int i=0;i<6;i++){
                float a=(float)(i*Math.PI/3);
                float xx=x+(float)Math.cos(a)*.28f,zz=z+(float)Math.sin(a)*.26f;
                box(xx,.60f,zz,.045f,.80f,.045f,pal[2]);
                sphere(xx,.98f,zz,.045f,pal[4],6);
            }
            sphere(x,1.2f,z,.20f,0xAFEEFF,6);
            cone(x,.25f,z,.23f,.35f,pal[1],0);
        }
        if((decorations&128)!=0){
            for(int i=0;i<7;i++)for(int j=0;j<5;j++){
                if((i+j)%3==0)continue;
                float x=-1.95f+i*.17f,z=1.32f+j*.16f;
                box(x,.32f,z,.14f,.32f,.09f,i%2==0?0x4B9975:0x67AA79);
            }
        }
    }
    private void lotus(float x,float z,float scale,int color){
        disc(x,.224f,z,scale*1.55f,scale*1.42f,0x368F79,0x93D0A0,-2);
        for(int petal=0;petal<8;petal++){
            float a=petal*(float)Math.PI/4;
            float ca=(float)Math.cos(a),sa=(float)Math.sin(a);
            tri(pt(x,.237f,z),pt(x+ca*scale*.80f-sa*scale*.24f,.25f,z+sa*scale*.80f+ca*scale*.24f),
                pt(x+ca*scale*1.23f,.37f,z+sa*scale*1.23f),color,1);
        }
        sphere(x,.31f,z,scale*.32f,0xFFF0AE,1);
    }
    private void lantern(float x,float z,int color){
        box(x,.43f,z,.055f,.52f,.055f,0x766451);
        box(x,.74f,z,.16f,.26f,.16f,color);
        box(x,.87f,z,.21f,.07f,.21f,0xC8A16C);
        sphere(x,.77f,z,.06f,0xFFF5C8,2.9f);
    }
    /** Curved, tiled hipped roof with raised eaves and actual under-roof beams.
     * The previous simple cone read like a toy hat, especially on Japanese temples.
     */
    private float[] roofPoint(float x,float z,float halfW,float halfD,float y,float rise,float t,float a){
        float c=(float)Math.cos(a),si=(float)Math.sin(a);
        float edge=Math.max(Math.abs(c),Math.abs(si));
        if(edge<.001f)edge=1;
        float rx=c/edge*halfW*t,rz=si/edge*halfD*t;
        float height=y+rise*(1f-t*t)+rise*.17f*(float)Math.pow(t,7);
        return pt(x+rx,height,z+rz);
    }
    private void tiledHipRoof(float x,float y,float z,float halfW,float halfD,float rise,int roof){
        int prev=materialHint;
        materialHint=2;
        final int perimeter=20;
        for(int ring=0;ring<4;ring++){
            float r0=.015f+ring*.246f,r1=.015f+(ring+1)*.246f;
            for(int k=0;k<perimeter;k++){
                float a=(float)(k*2*Math.PI/perimeter),b=(float)((k+1)*2*Math.PI/perimeter);
                int c=blend(roof,0x111C21,.055f+(ring%3)*.038f);
                quad(roofPoint(x,z,halfW,halfD,y,rise,r0,a),roofPoint(x,z,halfW,halfD,y,rise,r0,b),
                    roofPoint(x,z,halfW,halfD,y,rise,r1,b),roofPoint(x,z,halfW,halfD,y,rise,r1,a),c,0);
            }
        }
        // Deep wooden fascia, highlighted gilded corner tips and ceramic end caps.
        materialHint=3;
        for(int i=0;i<6;i++){
            float t=(float)i/6;
            for(int side=-1;side<=1;side+=2){
                box(x+(t-.5f)*halfW*2f,y+rise*.15f,z+side*halfD,halfW*.105f,rise*.13f,halfD*.052f,0x48302E);
                box(x+side*halfW,y+rise*.15f,z+(t-.5f)*halfD*2f,halfW*.052f,rise*.13f,halfD*.10f,0x5B3836);
            }
        }
        materialHint=10;
        for(int sx=-1;sx<=1;sx+=2)for(int sz=-1;sz<=1;sz+=2){
            cone(x+sx*halfW,y+rise*.19f,z+sz*halfD,rise*.075f,rise*.14f,0xDFB88B,0);
        }
        materialHint=prev;
    }
    private void pagoda(float x,float z,float size,int wall,int roof){
        final int prev=materialHint;
        materialHint=1;
        box(x,.21f+size*.18f,z,size*.76f,size*.37f,size*.68f,wall);
        int tiers=size>=.80f?4:size>=.44f?3:2;
        for(int floor=0;floor<tiers;floor++){
            float y=.33f+size*(floor*.29f);
            float shrink=1f-floor*.14f;
            float halfW=size*.56f*shrink,halfD=size*.51f*shrink;
            materialHint=1;
            box(x,y,z,halfW*1.52f,size*.22f,halfD*1.48f,wall);
            // Balconies, dark supporting columns and translucent lattice windows.
            materialHint=3;
            for(int side=-1;side<=1;side+=2){
                for(int k=-2;k<=2;k++){
                    float bx=x+k*halfW*.29f;
                    box(bx,y, z+side*halfD*.74f,size*.026f,size*.25f,size*.027f,0x59403A);
                }
                box(x,y-size*.11f,z+side*halfD*.88f,halfW*1.7f,size*.041f,size*.067f,0x775447);
            }
            materialHint=11;
            for(int k=-2;k<=2;k++){
                box(x+k*halfW*.29f,y,z+halfD*.79f,size*.10f,size*.10f,size*.028f,0xE4C78D);
            }
            tiledHipRoof(x,y+size*.085f,z,halfW*1.15f,halfD*1.17f,size*.29f,roof);
        }
        materialHint=10;
        for(int i=0;i<3;i++)box(x,.35f+size*(1.26f+i*.10f),z,size*.014f,size*.12f,size*.014f,0xD1AF77);
        sphere(x,.35f+size*1.59f,z,size*.052f,0xF0D3A1,0);
        materialHint=prev;
    }
    private void mexicanCitadel(float x,float z,float s){
        for(int i=0;i<5;i++){
            box(x,.19f+s*.10f+i*s*.19f,z,s*(2.02f-i*.25f),s*.19f,s*(1.44f-i*.16f),
                i%2==0?0xB98960:0xDDB57D);
        }
        hacienda(x-.72f*s,z+.08f,s*.70f);hacienda(x+.72f*s,z+.08f,s*.70f);
        box(x,.20f+s*1.13f,z,s*.58f,s*.22f,s*.56f,0xF0CF97);
        cone(x,.22f+s*1.24f,z,s*.42f,s*.52f,0xE0AA59,0);
        for(int i=0;i<6;i++){
            float xx=x+(i-2.5f)*s*.24f;
            box(xx,.55f,z+s*.71f,s*.11f,s*.62f,s*.075f,0xFFE0AF);
        }
        // Narrow carved stairway and alternating stone courses create scale.
        int saved=materialHint;materialHint=8;
        for(int step=0;step<17;step++){
            float yy=.22f+s*(step*.076f),zz=z+s*(.84f-step*.048f);
            box(x,yy,zz,s*.28f,s*.057f,s*.095f,step%2==0?0xB38B68:0xDCB98C);
        }
        for(int band=0;band<7;band++)for(int col=-7;col<=7;col++){
            float yy=.36f+s*band*.115f;
            float xx=x+col*s*.105f;
            box(xx,yy,z-s*.73f,s*.050f,s*.017f,s*.016f,0x8D6B57);
        }
        materialHint=saved;
    }
    private void hacienda(float x,float z,float s){
        box(x,.29f+s*.27f,z,s*.92f,s*.54f,s*.72f,0xE9C999);
        cone(x,.32f+s*.57f,z,s*.70f,s*.31f,0xB75645,0);
        box(x,.33f,z+s*.37f,s*.18f,s*.32f,s*.035f,0x71554A);
        for(int side=-1;side<=1;side+=2)box(x+side*s*.31f,.43f,z+s*.37f,s*.15f,s*.20f,s*.04f,0x64A1A2);
    }
    private void jadePagoda(float x,float z,float s){
        pagoda(x,z,s,0xD8DEBD,0x396F69);
        for(int i=-1;i<=1;i+=2){
            box(x+i*s*.67f,.42f,z+.36f*s,s*.075f,s*.50f,s*.075f,0xC9A86A);
            box(x+i*s*.67f,.71f,z+.36f*s,s*.26f,s*.10f,s*.21f,0x467E78);
        }
    }
    private void gopuram(float x,float z,float s){
        // Stepped stone gateway tower with colorful carved pilasters.
        int[] layer={0xBD996B,0xE9B86B,0xC79167,0xDDBE8F,0xAC7C68,0xE8BE88};
        for(int floor=0;floor<8;floor++){
            float y=.21f+(floor+.5f)*s*.19f;
            float w=s*(1.42f-floor*.115f);
            box(x,y,z,w,s*.18f,w*.75f,layer[floor%layer.length]);
            for(int side=-1;side<=1;side+=2){
                box(x+side*(w*.39f),y,z+w*.29f,s*.075f,s*.12f,s*.07f,
                    floor%2==0?0x6CABB2:0xDFA78D);
            }
        }
        // Rows of architectural miniature niches and gilded pilasters.
        final int saved=materialHint;materialHint=8;
        for(int floor=0;floor<8;floor++){
            float yy=.21f+(floor+.42f)*s*.19f,w=s*(1.42f-floor*.115f);
            for(int j=-4;j<=4;j++){
                float xx=x+j*w*.103f,zz=z+w*.39f;
                box(xx,yy,zz,s*.045f,s*.090f,s*.018f,
                    (j+floor)%3==0?0x7EABB0:floor%2==0?0xD9AC76:0xA37D62);
                if(j%2==0)sphere(xx,yy+s*.046f,zz,s*.023f,0xD5B77C,0);
            }
        }
        cone(x,.21f+s*1.52f,z,s*.25f,s*.41f,0xE8CE9A,0);
        box(x,.35f,z+s*.53f,s*.26f,s*.37f,s*.06f,0x433D3F);
        materialHint=saved;
    }
    private void lotusPalace(float x,float z,float s){
        disc(x,.20f,z,s*.90f,s*.79f,0x1B94B1,0x76DCD7,-2);
        box(x,.34f+s*.16f,z,s*1.15f,s*.34f,s*.94f,0xDCE7DE);
        for(int i=0;i<8;i++){
            float a=i*(float)Math.PI/4;
            float ca=(float)Math.cos(a),sa=(float)Math.sin(a);
            // Petal-shaped buttresses open outward from central glass tower.
            tri(pt(x,.48f+s*.10f,z),pt(x+ca*s*.43f-sa*s*.23f,.44f+s*.42f,z+sa*s*.43f+ca*s*.23f),
                pt(x+ca*s*.92f,.43f+s*.55f,z+sa*s*.92f),i%2==0?0xF9C8E3:0xBADFED,1);
        }
        cone(x,.42f+s*.18f,z,s*.35f,s*1.52f,0xA6D4DA,0);
        sphere(x,.46f+s*1.68f,z,s*.13f,0xFFE5EB,3);
    }
    private void moonPalace(float x,float z,float s){
        box(x,.30f,z,s*1.50f,s*.23f,s*.99f,0x79718C);
        for(int i=-2;i<=2;i++){
            float xx=x+i*s*.30f;
            box(xx,.28f+s*.48f,z+s*.33f,s*.115f,s*.95f,s*.11f,0xC3BDCF);
        }
        box(x,.30f+s*.98f,z,s*1.62f,s*.19f,s*.93f,0xB9B1CF);
        for(int i=-1;i<=1;i++){
            float xx=x+i*s*.58f;
            cone(xx,.33f+s*1.03f,z,s*.24f,s*.80f,0x524A7D,0);
        }
        for(int i=-2;i<=2;i++)lantern(x+i*s*.30f,z+s*.56f,0xEAC6A1);
    }
    private void skyCastle(float x,float z,float s){
        box(x,.27f,z,s*1.63f,s*.19f,s*1.39f,0x607F96);
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2){
            float xx=x+i*s*.72f,zz=z+j*s*.60f;
            box(xx,.30f+s*.49f,zz,s*.23f,s*.95f,s*.23f,0xB2C9D7);
            cone(xx,.33f+s*.95f,zz,s*.19f,s*.69f,0x3D738C,0);
        }
        box(x,.28f+s*.78f,z,s*.59f,s*1.53f,s*.56f,0xDAEBE9);
        cone(x,.32f+s*1.56f,z,s*.44f,s*1.04f,0x5C9CB2,0);
        sphere(x,.34f+s*2.56f,z,s*.16f,0x7CEAF6,3);
    }
    private void infinityPalace(float x,float z,float s){
        // Layered concentric towers; distinct asymmetric spires give a complex skyline.
        box(x,.26f,z,s*1.48f,s*.24f,s*1.25f,0x6E709C);
        for(int i=0;i<7;i++){
            float a=i*(float)(2*Math.PI/7);
            float xx=x+(float)Math.cos(a)*s*.67f,zz=z+(float)Math.sin(a)*s*.55f;
            float height=s*(.95f+(i%4)*.26f);
            box(xx,.29f+height*.5f,zz,s*.22f,height,s*.22f,i%2==0?0xB7B3D8:0x748CC1);
            cone(xx,.31f+height,zz,s*.18f,s*.48f,0x7A6CB7,0);
            sphere(xx,.32f+height+s*.49f,zz,s*.065f,0xD7C3FF,3);
        }
        box(x,.30f+s*1.20f,z,s*.48f,s*2.25f,s*.43f,0xC4C1DD);
        cone(x,.33f+s*2.34f,z,s*.29f,s*.95f,0x8068BE,0);
        sphere(x,.34f+s*3.30f,z,s*.13f,0xE8D4FF,3);
    }

    static IslandMesh make(int biome,List<Integer> planted,List<float[]> spots,int newestIndex){
        // Legacy signature preserved for old pure-Java tests; empty catalog means a genuinely barren world.
        return make(biome,planted,spots,newestIndex,Collections.<String>emptySet(),Collections.<WorldSceneObject>emptyList(),-1);
    }
    static final class WorldSceneObject {
        final String id;final float x,y;
        WorldSceneObject(String id,float x,float y){this.id=id;this.x=x;this.y=y;}
    }
    static IslandMesh make(int biome,List<Integer> legacy,List<float[]> legacySpots,int newestIndex,
                           Set<String> unlocked,List<WorldSceneObject> purchased,int newestPurchaseIndex){
        IslandMesh m=new IslandMesh(31L+biome*13L,biome,unlocked);m.terrain();
        for(int i=0;biome!=3 && i<legacy.size()&&i<160;i++){
            float[] pos=i<legacySpots.size()?legacySpots.get(i):null;
            float nx=pos==null?.12f+(i%7)*.1f:pos[0];
            float ny=pos==null?.69f+(i/7%4)*.05f:pos[1];
            float[] xy=scenePos(nx,ny);
            m.tree(xy[0],xy[1],.68f+((i*3)%5)*.10f,legacy.get(i),i==newestIndex?4f:0f);
        }
        int n=0;
        for(WorldSceneObject instance:purchased){
            if(n>240)break;
            if(biome==3 && !instance.id.equals("tulip") && !instance.id.equals("willow"))continue;
            boolean animateTree=n==newestPurchaseIndex;
            n++;
            float[] xy=scenePos(instance.x,instance.y);
            float x=xy[0],z=xy[1];
            switch(instance.id){
                case "flower":for(int k=0;k<5;k++)m.tuft(x+(k-2)*.055f,z+((k%3)-1)*.08f,.11f,true);break;
                case "tulip":for(int k=0;k<6;k++)m.tulip(x+(k-3)*.065f,z+((k%3)-1)*.075f,k);break;
                case "willow":m.tree(x,z,1.25f,7,animateTree?4f:0f);break;
                case "shrub":m.sphere(x,.31f,z,.23f,0x3B9864,1f);m.sphere(x+.12f,.36f,z,.16f,0x69B977,1f);break;
                case "oak":m.tree(x,z,1.03f,0,animateTree?4f:0f);break;
                case "pine":m.tree(x,z,1.09f,1,animateTree?4f:0f);break;
                case "birch":m.tree(x,z,.94f,4,animateTree?4f:0f);break;
                case "cherry":m.tree(x,z,1.09f,2,animateTree?4f:0f);break;
                case "maple":m.tree(x,z,1.08f,3,animateTree?4f:0f);break;
            }
        }
        return m;
    }
    static float[] scenePos(float nx,float ny){
        float x=clamp((nx-.5f)*5.2f,-2.42f,2.42f);
        float z=clamp(((ny-.64f)/.27f)*4.4f-2.2f,-2.15f,2.15f);
        float ratio=(x*x/7.56f)+(z*z/5.42f);
        if(ratio>1f){x*=.80f;z*=.80f;}
        return new float[]{x,z};
    }
}
