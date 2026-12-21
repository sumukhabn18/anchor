"""Bake stage-safe directional shadow visibility and material variation into existing colors.
No dependency on Android GPU lighting, no future-stage geometry leaks in shadows.
Uses NumPy/Numba offline only. Run once on freshly baked assets.
"""
from pathlib import Path
import struct,json,sys
import numpy as np
from numba import njit
from rebuild_realms_v42 import KEYS
@njit
def depth_raster(p,tri,depth):
    H,W=depth.shape
    for i in range(len(tri)):
        a,b,c=tri[i];x0,y0,z0=p[a];x1,y1,z1=p[b];x2,y2,z2=p[c];den=(y1-y2)*(x0-x2)+(x2-x1)*(y0-y2)
        if abs(den)<1e-8:continue
        for y in range(max(0,int(np.floor(min(y0,y1,y2)))),min(H,int(np.ceil(max(y0,y1,y2)))+1)):
            for x in range(max(0,int(np.floor(min(x0,x1,x2)))),min(W,int(np.ceil(max(x0,x1,x2)))+1)):
                u=((y1-y2)*(x+.5-x2)+(x2-x1)*(y+.5-y2))/den;v=((y2-y0)*(x+.5-x2)+(x0-x2)*(y+.5-y2))/den;t=1-u-v
                if min(u,v,t)<-1e-5:continue
                zz=u*z0+v*z1+t*z2
                if zz>depth[y,x]:depth[y,x]=zz

def shade(path):
    raw=path.read_bytes();jl=struct.unpack_from('<I',raw,12)[0];d=json.loads(raw[20:20+jl]);blob=bytearray(raw[28+jl:]);parts=[]
    def read(i,n):
        a=d['accessors'][i];v=d['bufferViews'][a['bufferView']];return np.frombuffer(blob,dtype={5126:'<f4',5125:'<u4',5123:'<u2',5121:'u1'}[a['componentType']],count=a['count']*n,offset=v.get('byteOffset',0)+a.get('byteOffset',0)).reshape(-1,n)
    for node in d['nodes']:
        if 'mesh' not in node:continue
        for p in d['meshes'][node['mesh']]['primitives']:
            xyz=read(p['attributes']['POSITION'],3).copy();norm=read(p['attributes']['NORMAL'],3).copy();tri=read(p['indices'],1).reshape(-1,3).astype(np.int32)
            parts.append((node['extras']['anchorStage'],node['name'],xyz,norm,tri,p))
    xyzall=np.concatenate([v[2] for v in parts]);occlusion=[np.zeros(len(v[2]),np.float32) for v in parts]
    for direction in [(-.60,-.72,1),(.65,-.15,1)]:
        eye=np.array(direction);eye/=np.linalg.norm(eye);right=np.cross([0,0,1],eye);right/=np.linalg.norm(right);up=np.cross(eye,right);R=np.stack([right,up,eye],axis=1);q=xyzall@R;lo=q.min(0);hi=q.max(0);sc=1016/max(hi[0]-lo[0],hi[1]-lo[1]);offset=4-lo[:2]*sc
        projections=[]
        for _,_,xyz,n,_,_ in parts:
            p=xyz@R;p[:,:2]=p[:,:2]*sc+offset;projections.append(p)
        depth=np.full((1024,1024),-1e6,dtype=np.float32)
        for st in range(13):
            indices=[i for i,v in enumerate(parts) if v[0]==st]
            # Do not cast shadows from optional decorations or animated objects that may not be present.
            for i in indices:
                if ' district ' in parts[i][1]:depth_raster(projections[i],parts[i][4],depth)
            for i in indices:
                _,name,xyz,n,_,p=parts[i];q=(xyz+n*.10)@R;q[:,:2]=q[:,:2]*sc+offset;xx=np.clip(q[:,0].astype(int),1,1022);yy=np.clip(q[:,1].astype(int),1,1022)
                sh=np.zeros(len(q),np.float32)
                for dx,dy in [(-1,0),(0,0),(1,0),(0,-1),(0,1)]:sh+=(depth[yy+dy,xx+dx]>q[:,2]+.24)*.2
                occlusion[i]+=sh*.5
    shaded=0
    for i,(_,name,xyz,n,tri,p) in enumerate(parts):
        mat=d['materials'][p['material']]['name'];em=any(x in mat for x in ('window','amethyst'))
        variation=1+.045*np.sin(xyz[:,0]*2.1+xyz[:,1]*2.6+xyz[:,2]*1.9)+.028*np.sin(xyz[:,0]*8.7-xyz[:,1]*7.3+xyz[:,2]*5.9)
        for tag,factor in [('anchorDayColor',.33),('anchorNightColor',.22)]:
            c=read(p['extras'][tag],4);shade=(1-occlusion[i]*factor)*(variation if not em else 1)
            c[:,:3]=np.clip(np.rint(c[:,:3].astype(float)*shade[:,None]),2,255).astype(np.uint8)
        shaded+=len(xyz)
    d['extras']['anchorStageSafeShadows']=42
    js=json.dumps(d,separators=(',',':')).encode();js+=b' '*(-len(js)%4)
    path.write_bytes(struct.pack('<4s4I',b'glTF',2,28+len(js)+len(blob),len(js),0x4e4f534a)+js+struct.pack('<II',len(blob),0x004e4942)+blob)
    print('SHADED',path.parent.name,shaded,flush=True)
if __name__=='__main__':
    root=Path(__file__).resolve().parents[1]/'app/src/main/assets/worlds'
    for key in sys.argv[1:] or KEYS:shade(root/key/(key+'_master.glb'))
