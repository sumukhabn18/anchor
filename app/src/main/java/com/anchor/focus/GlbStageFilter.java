package com.anchor.focus;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;

/** Filters a self-contained staged GLB scene before passing it to Filament.
 * All scene geometry lives in one file per realm, with each node tagged
 * extras.anchorStage = the first completed upgrade that reveals it.
 * Orphan meshes remain in the file but never enter the renderable scene.
 * This is VISUAL ONLY: it never edits saved purchases or Essence.
 */
final class GlbStageFilter {
    private static final int MAGIC = 0x46546C67;
    private static final int JSON_CHUNK = 0x4E4F534A;
    private static final int BIN_CHUNK = 0x004E4942;
    private GlbStageFilter(){}

    private static void markReachable(JSONArray nodes,int index,HashSet<Integer> seen) throws JSONException {
        if(index<0||index>=nodes.length()||!seen.add(index))return;
        JSONArray children=nodes.getJSONObject(index).optJSONArray("children");
        if(children!=null)for(int j=0;j<children.length();j++)markReachable(nodes,children.getInt(j),seen);
    }

    /** Select real vertex colors with offline directional shading. The unlit
     * material path intentionally bypasses scene illumination and GPU image
     * texture sampling, while the mesh/animation hierarchy stays identical. */
    private static void applyBakedLighting(JSONObject document,boolean night) throws JSONException {
        JSONArray meshes=document.getJSONArray("meshes");
        JSONArray accessors=document.getJSONArray("accessors");
        String key=night?"anchorNightColor":"anchorDayColor";
        for(int i=0;i<meshes.length();i++){
            JSONArray primitives=meshes.getJSONObject(i).getJSONArray("primitives");
            for(int j=0;j<primitives.length();j++){
                JSONObject primitive=primitives.getJSONObject(j);
                JSONObject attributes=primitive.getJSONObject("attributes");
                int color=primitive.getJSONObject("extras").getInt(key);
                if(accessors.getJSONObject(color).getInt("count")!=accessors.getJSONObject(attributes.getInt("POSITION")).getInt("count"))
                    throw new IllegalArgumentException("Baked color vertex count mismatch");
                attributes.put("COLOR_0",color);
            }
        }
        JSONArray materials=document.getJSONArray("materials");
        for(int i=0;i<materials.length();i++){
            JSONObject material=materials.getJSONObject(i);
            JSONObject old=material.getJSONObject("pbrMetallicRoughness");
            JSONArray factor=old.optJSONArray("baseColorFactor");
            double alpha=factor==null?1.0:factor.optDouble(3,1.0);
            JSONObject baked=new JSONObject();
            baked.put("baseColorFactor",new JSONArray().put(1.0).put(1.0).put(1.0).put(alpha));
            baked.put("metallicFactor",0.0).put("roughnessFactor",1.0);
            material.put("pbrMetallicRoughness",baked);
            material.remove("normalTexture");material.remove("occlusionTexture");
            material.remove("emissiveTexture");material.remove("emissiveFactor");
            material.put("extensions",new JSONObject().put("KHR_materials_unlit",new JSONObject()));
        }
        JSONArray extensions=document.optJSONArray("extensionsUsed");
        if(extensions==null)extensions=new JSONArray();
        boolean present=false;
        for(int i=0;i<extensions.length();i++)if("KHR_materials_unlit".equals(extensions.optString(i)))present=true;
        if(!present)extensions.put("KHR_materials_unlit");
        document.put("extensionsUsed",extensions);
        // This mode has no texture slots: don't ask the resource loader to decode images.
        document.remove("textures");document.remove("images");document.remove("samplers");
    }

    /** Mean linear colour of a COLOR_n accessor (float or normalized ubyte/ushort, VEC3/VEC4). */
    private static double[] meanColor(byte[] glb,int binStart,JSONObject document,int accessor) throws JSONException {
        JSONObject a=document.getJSONArray("accessors").getJSONObject(accessor);
        JSONObject view=document.getJSONArray("bufferViews").getJSONObject(a.getInt("bufferView"));
        int count=a.getInt("count"),type=a.getInt("componentType"),n="VEC4".equals(a.optString("type"))?4:3;
        int size=type==5126?4:type==5123?2:1;
        int stride=view.optInt("byteStride",0);if(stride==0)stride=n*size;
        int base=binStart+view.optInt("byteOffset",0)+a.optInt("byteOffset",0);
        ByteBuffer in=ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
        double[] sum=new double[3];int step=Math.max(1,count/4000);int used=0;
        for(int v=0;v<count;v+=step){
            int at=base+v*stride;
            if(at+3*size>glb.length)break;
            for(int c=0;c<3;c++){
                int o=at+c*size;
                sum[c]+=type==5126?in.getFloat(o):type==5123?(in.getShort(o)&0xFFFF)/65535.0:(glb[o]&0xFF)/255.0;
            }
            used++;
        }
        if(used>0)for(int c=0;c<3;c++)sum[c]/=used;
        return sum;
    }

    /** Re-colours the shared building kit with the realm's own palette and surface response.
     *  Baked mode keeps the authored vertex shading (contact shadows, sun side) and only shifts the hue
     *  through baseColorFactor; live PBR mode sets colour, roughness and metalness per material class.
     *  Materials outside the kit (glints, mist, glows) are left exactly as authored. */
    private static void applyPalette(JSONObject document,byte[] glb,int binStart,int realm,boolean baked) throws JSONException {
        RealmAtmosphere.Look look=RealmAtmosphere.of(realm);
        JSONArray materials=document.getJSONArray("materials");
        double[][] mean=new double[materials.length()][];
        if(baked){
            double[][] sum=new double[materials.length()][3];double[] weight=new double[materials.length()];
            JSONArray meshes=document.getJSONArray("meshes");
            for(int i=0;i<meshes.length();i++){
                JSONArray primitives=meshes.getJSONObject(i).getJSONArray("primitives");
                for(int j=0;j<primitives.length();j++){
                    JSONObject p=primitives.getJSONObject(j);
                    int m=p.optInt("material",-1);JSONObject extras=p.optJSONObject("extras");
                    if(m<0||m>=materials.length()||extras==null||!extras.has("anchorDayColor"))continue;
                    int acc=extras.getInt("anchorDayColor");
                    double w=document.getJSONArray("accessors").getJSONObject(acc).getInt("count");
                    double[] c=meanColor(glb,binStart,document,acc);
                    for(int k=0;k<3;k++)sum[m][k]+=c[k]*w;weight[m]+=w;
                }
            }
            for(int m=0;m<mean.length;m++)if(weight[m]>0){mean[m]=new double[3];for(int k=0;k<3;k++)mean[m][k]=sum[m][k]/weight[m];}
        }
        for(int i=0;i<materials.length();i++){
            JSONObject material=materials.getJSONObject(i);
            String name=material.optString("name","");
            int cls=RealmAtmosphere.classOf(name);
            if(cls<0||name.endsWith("_glint"))continue;
            float[] target=RealmAtmosphere.linearRgb(look.palette[cls]);
            float shade=RealmAtmosphere.shadeOf(name);
            JSONObject pbr=material.optJSONObject("pbrMetallicRoughness");
            if(pbr==null){pbr=new JSONObject();material.put("pbrMetallicRoughness",pbr);}
            JSONArray factor=pbr.optJSONArray("baseColorFactor");
            double alpha=factor==null?1.0:factor.optDouble(3,1.0);
            JSONArray out=new JSONArray();
            if(baked){
                if(mean[i]==null)continue;
                // Average baked shading of this material, so the authored light and shadow survive the re-colour.
                for(int k=0;k<3;k++)out.put(Math.max(0.0,Math.min(12.0,target[k]*shade*0.82/Math.max(0.004,mean[i][k]))));
            }else{
                if(pbr.has("baseColorTexture"))continue;
                for(int k=0;k<3;k++)out.put(Math.min(1.0,target[k]*shade));
                pbr.put("roughnessFactor",look.roughness[cls]).put("metallicFactor",look.metallic[cls]);
            }
            pbr.put("baseColorFactor",out.put(alpha));
        }
    }

    static ByteBuffer filter(byte[] original,int completedStage,int decorMask,boolean baked,boolean night) throws JSONException {
        return filter(original,completedStage,decorMask,baked,night,-1);
    }
    static ByteBuffer filter(byte[] original,int completedStage,int decorMask,boolean baked,boolean night,int realm) throws JSONException {
        if(original.length<28)throw new IllegalArgumentException("GLB header missing");
        ByteBuffer in=ByteBuffer.wrap(original).order(ByteOrder.LITTLE_ENDIAN);
        if(in.getInt(0)!=MAGIC || in.getInt(4)!=2 || in.getInt(8)!=original.length)
            throw new IllegalArgumentException("Invalid GLB header");
        int jsonLength=in.getInt(12);
        if(jsonLength<=0 || jsonLength>original.length-28 || in.getInt(16)!=JSON_CHUNK)
            throw new IllegalArgumentException("Invalid GLB JSON chunk");
        int binHeader=20+jsonLength;
        if(binHeader+8>original.length || in.getInt(binHeader+4)!=BIN_CHUNK)
            throw new IllegalArgumentException("Missing GLB binary chunk");
        int binLength=in.getInt(binHeader);
        if(binLength<0 || binHeader+8L+binLength>original.length)
            throw new IllegalArgumentException("Invalid GLB buffer length");

        JSONObject document=new JSONObject(new String(original,20,jsonLength,StandardCharsets.UTF_8).trim());
        if(baked)applyBakedLighting(document,night);
        if(realm>=0)applyPalette(document,original,binHeader+8,realm,baked);
        JSONArray nodes=document.getJSONArray("nodes");
        HashSet<Integer> visible=new HashSet<>();
        for(int i=0;i<nodes.length();i++){
            JSONObject node=nodes.getJSONObject(i);
            JSONObject extras=node.optJSONObject("extras");
            int required=extras==null?0:extras.optInt("anchorStage",0);
            int decor=extras==null?-1:extras.optInt("anchorDecorBit",-1);
            if(required<=completedStage && (decor<0 || (decorMask&(1<<decor))!=0)){
                visible.add(i);
            }else{
                // Retain node indices for animation tracks without creating a hidden renderable.
                node.remove("mesh");
            }
        }
        // Keep parent and child transforms intact. Only detach unopened nodes.
        for(int i=0;i<nodes.length();i++){
            JSONObject node=nodes.getJSONObject(i);
            JSONArray children=node.optJSONArray("children");
            if(children==null)continue;
            JSONArray kept=new JSONArray();
            for(int j=0;j<children.length();j++){
                int child=children.getInt(j);
                if(visible.contains(child))kept.put(child);
            }
            node.put("children",kept);
        }
        JSONArray scenes=document.getJSONArray("scenes");
        for(int i=0;i<scenes.length();i++){
            JSONObject scene=scenes.getJSONObject(i);
            JSONArray roots=scene.optJSONArray("nodes");
            if(roots==null)continue;
            JSONArray kept=new JSONArray();
            for(int j=0;j<roots.length();j++){
                int root=roots.getInt(j);
                if(visible.contains(root))kept.put(root);
            }
            scene.put("nodes",kept);
        }
        // Detached nodes are not part of the loaded Filament scene. Strip their animation
        // channels so early districts do not depend on a target that has not been built.
        HashSet<Integer> reachable=new HashSet<>();
        for(int i=0;i<scenes.length();i++){
            JSONArray roots=scenes.getJSONObject(i).optJSONArray("nodes");
            if(roots!=null)for(int j=0;j<roots.length();j++)markReachable(nodes,roots.getInt(j),reachable);
        }
        JSONArray animations=document.optJSONArray("animations");
        if(animations!=null){
            JSONArray active=new JSONArray();
            for(int i=0;i<animations.length();i++){
                JSONObject animation=animations.getJSONObject(i);
                JSONArray channels=animation.getJSONArray("channels"),samplers=animation.getJSONArray("samplers");
                JSONArray keptChannels=new JSONArray(),keptSamplers=new JSONArray();
                java.util.HashMap<Integer,Integer> remap=new java.util.HashMap<>();
                for(int j=0;j<channels.length();j++){
                    JSONObject channel=channels.getJSONObject(j);
                    int target=channel.getJSONObject("target").optInt("node",-1);
                    if(!reachable.contains(target))continue;
                    int old=channel.getInt("sampler");Integer next=remap.get(old);
                    if(next==null){next=keptSamplers.length();keptSamplers.put(samplers.getJSONObject(old));remap.put(old,next);}
                    channel.put("sampler",next);keptChannels.put(channel);
                }
                if(keptChannels.length()>0){animation.put("channels",keptChannels);animation.put("samplers",keptSamplers);active.put(animation);}
            }
            if(active.length()>0)document.put("animations",active);else document.remove("animations");
        }
        byte[] json=document.toString().getBytes(StandardCharsets.UTF_8);
        int padded=(json.length+3)&~3;
        int total=12+8+padded+8+binLength;
        ByteBuffer out=ByteBuffer.allocateDirect(total).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(MAGIC).putInt(2).putInt(total).putInt(padded).putInt(JSON_CHUNK);
        out.put(json);
        while(out.position()<20+padded)out.put((byte)' ');
        out.putInt(binLength).putInt(BIN_CHUNK);
        out.put(original,binHeader+8,binLength);
        out.flip();
        return out;
    }
}
