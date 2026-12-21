"""Bake texture-derived colors and directional shading in actual realm geometry.
Original PBR textures/materials are retained. Runtime can select two portable
unlit color sets without relying on GPU texture sampling or scene lights.
Requires numpy and Pillow only to regenerate; baked GLBs are included.
"""
from pathlib import Path
from io import BytesIO
import json, struct, sys
import numpy as np
from PIL import Image

KEYS='sakura sol jade chola emerald lotus arcane moonlit celestial skyglass bazaar infinity'.split()

def linear(x):return np.where(x<=.04045,x/12.92,((x+.055)/1.055)**2.4)
def srgb(x):return np.where(x<=.0031308,12.92*x,1.055*np.maximum(x,0)**(1/2.4)-.055)
def unit(v):return v/np.maximum(np.linalg.norm(v,axis=-1,keepdims=True),1e-10)
def bake(path):
    raw=path.read_bytes();jl=struct.unpack_from('<I',raw,12)[0]
    d=json.loads(raw[20:20+jl]);blob=bytearray(raw[28+jl:]); original_bytes=len(blob)
    def read(i,n):
        a=d['accessors'][i];v=d['bufferViews'][a['bufferView']];assert a['componentType']==5126 and not v.get('byteStride')
        return np.frombuffer(blob,dtype='<f4',offset=v.get('byteOffset',0)+a.get('byteOffset',0),count=a['count']*n).reshape(-1,n).copy()
    def data(c):
        # normalized unsigned-byte linear COLOR_0, 4-byte aligned.
        b=np.ascontiguousarray(np.rint(np.clip(c,0,1)*255),dtype=np.uint8)
        start=len(blob);blob.extend(b.tobytes());view=len(d['bufferViews']);d['bufferViews'].append(dict(buffer=0,byteOffset=start,byteLength=b.nbytes,target=34962))
        i=len(d['accessors']);d['accessors'].append(dict(bufferView=view,componentType=5121,normalized=True,count=len(b),type='VEC4'))
        return i
    textures={}; vertices=0; day_luma=[];night_luma=[]
    for mesh in d['meshes']:
        for p in mesh['primitives']:
            a=p['attributes'];m=d['materials'][p['material']];pbr=m['pbrMetallicRoughness']; extras=p.setdefault('extras',{})
            if 'anchorDayColor' in extras:
                assert 'anchorNightColor' in extras
                continue  # preserve proven v36 colors; append only for new primitives
            n=unit(read(a['NORMAL'],3));uv=read(a['TEXCOORD_0'],2);count=len(n);vertices+=count
            # The authored geometry is Z-up inside a Y-up root. Shade in the original
            # local Z-up coordinates. All current mesh scales are uniform / positive.
            tex=pbr.get('baseColorTexture');factor=np.array(pbr.get('baseColorFactor',[1,1,1,1]),dtype=float)
            if tex:
                ti=tex['index']
                if ti not in textures:
                    im=d['images'][d['textures'][ti]['source']];v=d['bufferViews'][im['bufferView']];off=v.get('byteOffset',0)
                    pixels=np.asarray(Image.open(BytesIO(bytes(blob[off:off+v['byteLength']]))).convert('RGB'),dtype=np.float32)/255
                    textures[ti]=linear(pixels)
                pix=textures[ti];h,w=pix.shape[:2];u=(uv[:,0]%1)*w;v=(uv[:,1]%1)*h
                x=u.astype(int)%w;y=v.astype(int)%h;xf=(u-np.floor(u))[:,None];yf=(v-np.floor(v))[:,None]
                sample=(pix[y,x]*(1-xf)+pix[y,(x+1)%w]*xf)*(1-yf)+(pix[(y+1)%h,x]*(1-xf)+pix[(y+1)%h,(x+1)%w]*xf)*yf
                # Blend fine sample with its material mean to avoid noisy subpixel speckle.
                base=(.72*sample+.28*pix.mean(axis=(0,1)))*factor[:3]
            else:base=np.broadcast_to(factor[:3],(count,3)).copy()
            name=m.get('name','').lower();em=np.array(m.get('emissiveFactor',[0,0,0]),float)
            # Soft overhead light, a broad key, and warm reflected light. The minimum
            # ambient reflects a daylight art direction, not a physically exact bake.
            up=(n[:,2]+1)*.5;key=np.maximum(0,n@unit(np.array([-.45,-.55,.88])));fill=np.maximum(0,n@unit(np.array([.60,.35,.65])))
            light=.48+.26*up+.36*key+.12*fill
            base=np.clip(base,0,1)
            day=np.clip(base*light[:,None]*np.array([1.06,1.01,.95])+.012,0,1)
            night=np.clip(base*(.38+.16*up+.22*key+.16*fill)[:,None]*np.array([.72,.87,1.10])+.009,0,1)
            if np.any(em>0):
                day=np.maximum(day,np.clip(em*.6,0,1));night=np.maximum(night,np.clip(em*.86,0,1))
            # glTF vertex colors are LINEAR, and the material alpha is retained at runtime.
            extras['anchorDayColor']=data(np.column_stack((day,np.ones(count))))
            extras['anchorNightColor']=data(np.column_stack((night,np.ones(count))))
            day_luma.append(float(np.mean(day@np.array([.2126,.7152,.0722]))))
            night_luma.append(float(np.mean(night@np.array([.2126,.7152,.0722]))))
    d['buffers'][0]['byteLength']=len(blob)
    d.setdefault('extras',{})['anchorBakedLightingVersion']=36
    b=json.dumps(d,separators=(',',':')).encode();b+=b' ' * (-len(b)%4);assert len(blob)%4==0
    out=struct.pack('<4s4I',b'glTF',2,28+len(b)+len(blob),len(b),0x4e4f534a)+b+struct.pack('<II',len(blob),0x004e4942)+blob
    path.write_bytes(out)
    print(f'{path.parent.name}: {vertices:,} colored vertices; added {len(blob)-original_bytes:,} bytes; mean primitive luminance day={np.mean(day_luma):.3f} night={np.mean(night_luma):.3f}')

if __name__=='__main__':
    root=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[1]/'app/src/main/assets/worlds'
    for key in KEYS:bake(root/key/(key+'_master.glb'))
