"""CPU orthographic QA render of the actual baked GLB geometry, not Android.
Needs numpy, Pillow, numba. Omits translucent objects and runtime animations.
"""
from pathlib import Path
import json,struct,sys
import numpy as np
from numba import njit
from PIL import Image,ImageDraw,ImageFont

def transform(node):
    if 'matrix' in node:return np.array(node['matrix']).reshape(4,4).T
    x,y,z,w=node.get('rotation',[0,0,0,1]);m=np.eye(4)
    m[:3,:3]=np.array([[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]])@np.diag(node.get('scale',[1]*3))
    m[:3,3]=node.get('translation',[0]*3);return m

@njit(cache=False)
def raster(p,tri,c,zbuf,pix):
    H,W=zbuf.shape
    for i in range(len(tri)):
        a,b,d=tri[i];x0,y0,z0=p[a];x1,y1,z1=p[b];x2,y2,z2=p[d];den=(y1-y2)*(x0-x2)+(x2-x1)*(y0-y2)
        if abs(den)<1e-9:continue
        for y in range(max(0,int(np.floor(min(y0,y1,y2)))),min(H,int(np.ceil(max(y0,y1,y2)))+1)):
            for x in range(max(0,int(np.floor(min(x0,x1,x2)))),min(W,int(np.ceil(max(x0,x1,x2)))+1)):
                u=((y1-y2)*(x+.5-x2)+(x2-x1)*(y+.5-y2))/den
                v=((y2-y0)*(x+.5-x2)+(x0-x2)*(y+.5-y2))/den; t=1-u-v
                if min(u,v,t)<-1e-6:continue
                z=u*z0+v*z1+t*z2
                if z<=zbuf[y,x]:continue
                zbuf[y,x]=z
                for channel in range(3):pix[y,x,channel]=u*c[a,channel]+v*c[b,channel]+t*c[d,channel]

def render(path,stage,size=(500,320),night=False):
    raw=path.read_bytes();jl=struct.unpack_from('<I',raw,12)[0];j=json.loads(raw[20:20+jl]);blob=raw[28+jl:]
    def read(i,n):
        a=j['accessors'][i];v=j['bufferViews'][a['bufferView']];return np.frombuffer(blob,dtype={5126:'<f4',5125:'<u4',5123:'<u2',5121:'u1'}[a['componentType']],offset=v.get('byteOffset',0)+a.get('byteOffset',0),count=a['count']*n).reshape(-1,n)
    allp=[];parts=[]
    def visit(i,M):
        node=j['nodes'][i];e=node.get('extras',{});m=M@transform(node)
        if e.get('anchorStage',0)>stage or 'anchorDecorBit' in e:return
        if 'mesh' in node:
            for p in j['meshes'][node['mesh']]['primitives']:
                if j['materials'][p['material']].get('alphaMode')=='BLEND':continue
                v=read(p['attributes']['POSITION'],3)@m[:3,:3].T+m[:3,3]
                c=read(p['extras']['anchorNightColor' if night else 'anchorDayColor'],4)[:,:3].astype(np.float32)/255
                tri=read(p['indices'],1).reshape(-1,3).astype(np.int32)
                allp.append(v);parts.append((v,tri,c))
        for child in node.get('children',[]):visit(child,m)
    for i in j['scenes'][j.get('scene',0)]['nodes']:visit(i,np.eye(4))
    xyz=np.concatenate(allp);eye=np.array([.61,.77,1.0]);eye/=np.linalg.norm(eye);right=np.cross([0,1,0],eye);right/=np.linalg.norm(right);up=np.cross(eye,right);R=np.stack([right,-up,eye],axis=1);proj=xyz@R;lo=proj.min(0);hi=proj.max(0);W,H=size;sc=.90*min(W/(hi[0]-lo[0]),H/(hi[1]-lo[1]));ctr=(hi+lo)*.5
    bg=np.linspace(0,1,H)[:,None,None];rgb0=np.array([.035,.065,.12]);rgb1=np.array([.28,.38,.47]);pix=np.broadcast_to(rgb0*(1-bg)+rgb1*bg,(H,W,3)).copy().astype(np.float32);zb=np.full((H,W),-np.inf,dtype=np.float32)
    for v,t,c in parts:
        p=(v@R-ctr);p[:,:2]*=sc;p[:,:2]+=[W/2,H/2];raster(p,t,c,zb,pix)
    rgb=np.where(pix<=.0031308,12.92*pix,1.055*np.maximum(pix,0)**(1/2.4)-.055)
    assert np.isfinite(zb).sum()>W*H*.04
    return Image.fromarray(np.round(np.clip(rgb,0,1)*255).astype('u1'))

if __name__=='__main__':
    root=Path(__file__).resolve().parents[1]/'app/src/main/assets/worlds'
    key='sakura';p=root/key/(key+'_master.glb');sheet=Image.new('RGB',(1500,390),'#0d1d27');draw=ImageDraw.Draw(sheet)
    try:font=ImageFont.truetype('DejaVuSans.ttf',20)
    except OSError:font=ImageFont.load_default()
    for i,stage in enumerate((0,6,12)):
        im=render(p,stage);sheet.paste(im,(i*500,48));draw.text((i*500+15,15),f'Sakura · {stage}/12 built',font=font,fill='white')
    draw.text((15,371),'CPU geometry check · baked color data · not an Android screenshot',font=font,fill='#a7b8be')
    sheet.save(sys.argv[1]);print('Rendered Sakura stages 0, 6 and 12 from actual baked GLB data')
