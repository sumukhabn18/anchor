#!/usr/bin/env python3
"""Original Infinity Castle glTF stage baker for Anchor.

Creates 13 stage-accurate binary glTFs using trimesh with glTF PBR materials,
procedural original textures, rigged keyframe animations (water / magic crystals),
plus geometry audit JSON. Independent of Blender; import the resulting GLBs
into Blender to art-direct and export through Blender's glTF addon.
"""
import os, json, math, io, struct, copy, hashlib, argparse
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
import trimesh
from trimesh.visual.material import PBRMaterial
from trimesh.visual.texture import TextureVisuals

ROOT=Path(__file__).resolve().parent
ASSETS=ROOT/'infinity_castle_assets'
TEX=ASSETS/'textures'
STAGES=ASSETS/'stages'
for d in (TEX,STAGES):d.mkdir(parents=True,exist_ok=True)
SEED=73011
rng=np.random.default_rng(SEED)

def texture(name, col, kind, n=384):
    r=np.random.default_rng(SEED+sum(map(ord,name)))
    a=np.array(col,dtype=np.float32)[None,None,:]*np.ones((n,n,1),dtype=np.float32)
    noise=r.normal(0,12,(n,n,1)).astype(np.float32)
    coarse=r.normal(0,7,(32,32)); coarse=np.array(Image.fromarray(np.uint8(np.clip(coarse+127,0,255))).resize((n,n),Image.Resampling.BICUBIC)).astype(np.float32)-127
    a+=(noise+coarse[:,:,None])*({"stone":1.2,"roof":0.55,"water":0.15,"glow":0.05}.get(kind,1.0))
    if kind in ('stone','moss','marble'):
        for k in range(0,n,max(22,n//12)):
            a[k:k+2,:]*=0.63
            shift=0 if (k//32)%2 else n//10
            for x in range(shift,n,n//5): a[k:min(k+n//12,n),x:x+2]*=.63
        if kind=='moss':
            gr=r.random((n,n))
            a[gr>.84]*=np.array([.57,1.23,.64])
    elif kind=='roof':
        for y in range(0,n,24):
            a[y:y+3]*=.65
            for x in range((y//24%2)*16,n,32):a[y:y+24,x:x+2]*=.72
    elif kind=='wood':
        for x in range(0,n,7):a[:,x:x+2]*=r.uniform(.75,.96)
    elif kind=='water':
        for y in range(n):
            a[y,:,:]+=(math.sin(y/8)+math.sin(y/17+1))*8
    elif kind=='glow':
        x,y=np.mgrid[0:n,0:n];v=np.sin(x/14)*np.cos(y/19)
        a+=v[:,:,None]*8
    a=np.uint8(np.clip(a,0,255))
    im=Image.fromarray(a,'RGB')
    p=TEX/(name+'.png');im.save(p,optimize=True)
    return im

MATERIALS={
 'sandstone':([142,133,127], 'stone',0.02,.84),
 'basalt':([49,56,78],'stone',0.01,.91),
 'white_marble':([194,187,176],'marble',0.02,.64),
 'slate_roof':([70,57,103],'roof',0.18,.48),
 'patina_copper':([70,127,131],'roof',0.75,.3),
 'gold':([190,144,74],'metal',0.91,.24),
 'wood':([104,65,68],'wood',0.01,.71),
 'moss_stone':([91,114,91],'moss',0.0,.92),
 'water':([32,83,126],'water',.22,.21),
 'window':([44,180,209],'glow',.14,.27),
 'amethyst':([118,77,199],'glow',.07,.22),
 'cherry':([159,107,139],'glow',0,.9),
 'foliage':([42,86,76],'moss',.01,.9),
 'cloud':([185,180,187],'glow',0,1.0),
 }
MAT={}
for name,(color,kind,metal,rough) in MATERIALS.items():
    im=texture(name,color,kind)
    lum=np.asarray(im.convert('L'),dtype=np.float32)/255
    dx=np.roll(lum,-1,axis=1)-np.roll(lum,1,axis=1)
    dy=np.roll(lum,-1,axis=0)-np.roll(lum,1,axis=0)
    k=7.0 if kind in ('stone','moss','roof') else 3.0
    nrm=np.stack([-dx*k,-dy*k,np.ones_like(lum)],axis=-1)
    nrm/=np.maximum(np.linalg.norm(nrm,axis=-1,keepdims=True),1e-6)
    norm=Image.fromarray(np.uint8(np.clip(nrm*.5*255+127.5,0,255)),'RGB')
    norm.save(TEX/(name+'_normal.png'),optimize=True)
    MAT[name]=PBRMaterial(name=name, baseColorTexture=im, normalTexture=norm, metallicFactor=metal, roughnessFactor=rough,
        alphaMode='OPAQUE', doubleSided=True,
        emissiveFactor=([0.25,0.75,1.0] if name=='window' else [0.34,0.13,0.78] if name=='amethyst' else [0.0,0.0,0.0]))

# A mesh builder stores UV-unwrapped vertices, avoiding glTF primitives without UVs.
class Builder:
    def __init__(self): self.verts=[];self.uvs=[];self.faces=[]
    def quad(self,a,b,c,d,uvscale=(1,1)):
        i=len(self.verts);self.verts.extend([a,b,c,d]);u,v=uvscale
        self.uvs.extend([[0,0],[u,0],[u,v],[0,v]])
        self.faces.extend([[i,i+1,i+2],[i,i+2,i+3]])
    def box(self,centre,size):
        x,y,z=map(float,centre);dx,dy,dz=np.array(size,float)/2
        X0,X1=x-dx,x+dx;Y0,Y1=y-dy,y+dy;Z0,Z1=z-dz,z+dz
        self.quad((X0,Y0,Z0),(X1,Y0,Z0),(X1,Y0,Z1),(X0,Y0,Z1))
        self.quad((X1,Y1,Z0),(X0,Y1,Z0),(X0,Y1,Z1),(X1,Y1,Z1))
        self.quad((X1,Y0,Z0),(X1,Y1,Z0),(X1,Y1,Z1),(X1,Y0,Z1))
        self.quad((X0,Y1,Z0),(X0,Y0,Z0),(X0,Y0,Z1),(X0,Y1,Z1))
        self.quad((X0,Y0,Z1),(X1,Y0,Z1),(X1,Y1,Z1),(X0,Y1,Z1))
        self.quad((X0,Y1,Z0),(X1,Y1,Z0),(X1,Y0,Z0),(X0,Y0,Z0))
    def cone(self, x,y,base,height,r1,r2,nsides=12):
        for i in range(nsides):
            a=2*math.pi*i/nsides;b=2*math.pi*(i+1)/nsides
            v1=(x+r1*math.cos(a),y+r1*math.sin(a),base)
            v2=(x+r1*math.cos(b),y+r1*math.sin(b),base)
            v3=(x+r2*math.cos(b),y+r2*math.sin(b),base+height)
            v4=(x+r2*math.cos(a),y+r2*math.sin(a),base+height)
            self.quad(v1,v2,v3,v4)
    def beam(self,a,b,radius=.25,depth=.4):
        a=np.array(a,float);b=np.array(b,float)
        centre=(a+b)/2;vec=b-a;length=np.linalg.norm(vec)
        if length<1e-4:return
        tangent=np.array([-vec[1],vec[0],0]);tangent=tangent/(np.linalg.norm(tangent)+1e-8)
        up=np.array([0,0,1.]);
        for sa,sb in [(1,1),(-1,-1)]:
            p0=a+tangent*radius*sa; p1=b+tangent*radius*sa
            self.quad(p0+up*depth/2,p1+up*depth/2,p1-up*depth/2,p0-up*depth/2)
        self.quad(a+tangent*radius+up*depth/2,b+tangent*radius+up*depth/2,b-tangent*radius+up*depth/2,a-tangent*radius+up*depth/2)
    def count(self): return len(self.verts),len(self.faces)
    def mesh(self,material):
        if not self.verts:return None
        mesh=trimesh.Trimesh(vertices=np.array(self.verts,dtype=np.float32),faces=np.array(self.faces,dtype=np.int32),process=False,validate=False)
        mesh.visual=TextureVisuals(uv=np.array(self.uvs,dtype=np.float32),material=MAT[material]);return mesh

class World:
    def __init__(self):
        self.parts={k:Builder() for k in MATERIALS}
        self.special={}
    def box(self,mat,centre,size):self.parts[mat].box(centre,size)
    def cone(self,mat,x,y,z,h,r1,r2,nsides=12):self.parts[mat].cone(x,y,z,h,r1,r2,nsides)
    def beam(self,mat,a,b,w=.2,h=.3):self.parts[mat].beam(a,b,w,h)
    def disk(self,mat,x,y,z,r,depth=1,sides=32):self.cone(mat,x,y,z,depth,r,r,sides)
    def arch(self,x,y,z,width=5,height=7,material='sandstone',axis=0):
        # stone side columns, keystone and tapered gothic split cap
        if axis==0:
            self.box(material,(x-width/2,y,z+height/2),(.6,1.0,height))
            self.box(material,(x+width/2,y,z+height/2),(.6,1.0,height))
            self.beam('gold',(x-width/2,y,z+height),(x,y,z+height+2),.18,.24)
            self.beam('gold',(x,y,z+height+2),(x+width/2,y,z+height),.18,.24)
        else:
            self.box(material,(x,y-width/2,z+height/2),(1,.6,height))
            self.box(material,(x,y+width/2,z+height/2),(1,.6,height))
    def house(self,x,y,z,scale=1,variant=0):
        s=scale
        self.box('sandstone',(x,y,z+2*s),(4*s,4*s,4*s))
        self.box('basalt',(x,y,z+.22*s),(5*s,4.8*s,.44*s))
        self.box('slate_roof',(x,y,z+4.2*s),(5.3*s,5.3*s,.6*s))
        self.cone('patina_copper',x,y,z+4.4*s,2*s,3.2*s,.25*s,4)
        for fx in (-1.2,1.2):
            self.box('wood',(x+fx*s,y-2.02*s,z+2.4*s),(.7*s,.16*s,1.9*s))
            self.box('window',(x+fx*s,y-2.12*s,z+2.45*s),(.42*s,.11*s,1.42*s))
        self.box('gold',(x,y-2.15*s,z+4.1*s),(3.2*s,.13*s,.12*s))
        if variant%2==0:
            self.cone('gold',x,y,z+6.3*s,.9*s,.25*s,0,8)
    def palace(self,x,y,z,size=1,floors=3,hero=False):
        s=size
        self.box('basalt',(x,y,z+.5*s),(14*s,11*s,1*s))
        for f in range(floors):
            base=z+1*s+f*4.8*s
            self.box('white_marble',(x,y,base+2.2*s),(12.2*s,9.5*s,4.4*s))
            self.box('slate_roof',(x,y,base+4.55*s),(15*s,11.8*s,.85*s))
            # peaked tier with copper ornament
            self.cone('slate_roof',x,y,base+4.8*s,2.4*s,8.6*s,.9*s,8)
            self.box('gold',(x,y,base+4.75*s),(14*s,10.9*s,.12*s))
            for sx in (-4.7,-2.7,-.7,1.3,3.3):
                for sy in (-4.85,4.85):
                    self.box('wood',(x+sx*s,y+sy*s,base+2.5*s),(.85*s,.15*s,2.2*s))
                    self.box('window',(x+sx*s,y+sy*s*1.015,base+2.55*s),(.52*s,.09*s,1.85*s))
            for sx in (-5.85,5.85):
                self.cone('basalt',x+sx*s,y-4*s,base+4.65*s,2.7*s,.5*s,.12*s,12)
        cap=z+1*s+floors*4.8*s
        self.cone('gold',x,y,cap+1*s,4*s,.78*s,0,14)
        if hero:
            for a in range(8):
                theta=2*math.pi*a/8
                cx=x+math.cos(theta)*7*s;cy=y+math.sin(theta)*5*s
                self.cone('gold',cx,cy,z+2*s, floors*4.6*s,.14*s,.14*s,12)
    def tower(self,x,y,z,s=1,levels=4):
        self.disk('basalt',x,y,z,3.9*s,.9*s,20)
        for f in range(levels):
            zz=z+.9*s+f*4.0*s
            self.cone('white_marble',x,y,zz,3.8*s,2.3*s,2.0*s,16)
            self.disk('slate_roof',x,y,zz+3.75*s,3.2*s,.55*s,18)
            self.cone('slate_roof',x,y,zz+4.2*s,1.5*s,3.4*s,1.2*s,16)
            for k in range(8):
                a=math.tau*k/8
                self.box('window',(x+math.cos(a)*2.25*s,y+math.sin(a)*2.25*s,zz+1.9*s),(.38*s,.38*s,1.65*s))
                self.cone('gold',x+math.cos(a)*3*s,y+math.sin(a)*3*s,zz+4*s,.8*s,.17*s,0,8)
        self.cone('gold',x,y,z+.9*s+levels*4*s,4*s,.8*s,0,16)
    def tree(self,x,y,z,s=1,kind='cypress'):
        self.cone('wood',x,y,z,6*s,.37*s,.2*s,8)
        if kind=='cherry':
            for k in range(6):
                t=math.tau*k/6;h=4.5*s+(k%3)*.4*s
                self.cone('cherry',x+math.cos(t)*2.2*s,y+math.sin(t)*2.2*s,z+h,3.9*s,2.7*s,.4*s,10)
        else:
            for k in range(3):
                self.cone('foliage',x,y,z+3*s+k*2.4*s,4.4*s,2.5*s-k*.4*s,.35*s,12)
    def crystal(self,x,y,z,s=1):
        self.cone('amethyst',x,y,z,3*s,.7*s,1.5*s,6)
        self.cone('amethyst',x,y,z+3*s,2*s,1.5*s,0,6)
        self.cone('gold',x,y,z-.2*s,.7*s,1.8*s,1.3*s,10)
    def archbridge(self,a,b,height=2,width=2.4):
        a=np.array(a,float);b=np.array(b,float)
        for i in range(13):
            t=i/12
            x,y=(a[:2]*(1-t)+b[:2]*t)
            z=a[2]*(1-t)+b[2]*t+math.sin(math.pi*t)*height
            self.box('sandstone',(x,y,z),(width,1.3,0.38))
            if i%2==0:
                self.box('gold',(x-width/2+.15,y,z+.8),(.13,.23,1.4))
                self.box('gold',(x+width/2-.15,y,z+.8),(.13,.23,1.4))
        self.beam('basalt',a+np.array([0,0,-1]),b+np.array([0,0,-1]),.33,.5)

def build_world(stage):
    w=World()
    # Stage zero: a geological mesa, fractured strata, water terraces and starward mountains.
    w.disk('basalt',0,0,-8,55,8,64)
    w.disk('moss_stone',0,0,-1.3,51,1.3,64)
    w.disk('sandstone',0,0,-1.0,38,.6,56)
    for i in range(40):
        a=math.tau*i/40;rad=44+math.sin(i*.67)*3; x=math.cos(a)*rad; y=math.sin(a)*rad
        w.cone('basalt',x,y,-18+(i%4)*.6,18+(i%5)*1.5,3.8,2.8,7)
        if i%3==0:w.cone('moss_stone',x,y,-2,2.3,3.3,2.4,7)
    for x,y in [(0,-30),(-25,5),(28,12)]:
        w.disk('water',x,y,-.6,8,0.08,28)
        for j in range(10):
            w.box('water',(x+math.cos(j*.67)*2.4,y+math.sin(j*.67)*2.4,-.5),(.19,.85,.025))
    if stage>=1:
        # East entry road / paving tiles / arch
        for i in range(27):
            w.box('white_marble',(0,-35+i*2,-.26), (4.8,1.35,.28))
            if i%2==0:
                w.box('gold',(0,-35+i*2,-.11),(3.8,.08,.05))
        w.arch(0,-27,.15,8,7)
        for x in (-4,4):w.cone('gold',x,-27,6,2,.38,0,8)
    if stage>=2:
        # Cascading waterfall suspended from a north terrace.
        w.box('basalt',(0,32,5),(27,9,10))
        w.box('moss_stone',(0,29,10.7),(30,12,1.4))
        for k in range(7):
            x=-10+k*3.3
            w.box('water',(x,34,2.5),(2.1,.15,15))
            w.box('window',(x,34.16,2.5),(.32,.12,14.5))
        w.disk('water',0,39,-.18,14,.10,40)
    if stage>=3:
        for i in range(36):
            a=i*2.39996;r=14+(i%6)*4
            x=r*math.cos(a);y=r*math.sin(a)
            if abs(x)<7 and -35<y<17:continue
            w.tree(x,y,.5,.7+(i%4)*.18,'cherry' if i%6==0 else 'cypress')
        for x,y in ((-32,-19),(30,-12),(-20,26),(19,22)):
            w.crystal(x,y,.6,1.4)
    if stage>=4:
        for i in range(16):
            a=math.tau*i/16;r=28
            x=r*math.cos(a);y=r*math.sin(a)
            w.house(x,y,1.0,.58 if i%2 else .75,i)
            if i%4==0:w.cone('gold',x,y,7.5,1,.27,0,12)
    if stage>=5:
        w.box('basalt',(0,2,2),(21,18,6))
        w.disk('white_marble',0,2,5.2,14,1,32)
        for i in range(12):
            a=i*math.tau/12
            w.cone('gold',math.sin(a)*11,2+math.cos(a)*9,5,3.3,.3,.3,8)
    if stage>=6:
        w.palace(0,2,5.2,1,3,hero=True)
        for x,y in ((-13,12),(13,12),(-13,-7),(13,-7)):
            w.tower(x,y,1,.67,3)
    if stage>=7:
        for x,y in ((-26,19),(25,20),(-20,-25),(24,-24)):
            w.archbridge((x,y,3),(x*.45,y*.45,7.5),height=5,width=2.5)
        for a in range(16):
            ang=math.tau*a/16
            w.box('gold',(20*math.cos(ang),20*math.sin(ang),3.4),(.6,.6,1.8))
    if stage>=8:
        for i in range(9):
            a=math.tau*i/9+.15;r=34
            x=r*math.cos(a);y=r*math.sin(a)
            w.tower(x,y,.7,.48+(i%3)*.11,2+(i%2))
            w.arch(x,y,0,3.2,3,axis=(i%2))
    if stage>=9:
        for x,y in ((0,35),(-29,0),(29,0),(-20,24),(20,24)):
            w.tower(x,y,2.4,.9,4)
        for i in range(40):
            a=math.tau*i/40;r=43
            if i%3==0:w.cone('gold',r*math.cos(a),r*math.sin(a),0,3.5,.17,0,8)
    if stage>=10:
        w.palace(0,2,22,.82,4,True)
        for x,y in ((-5,-7),(5,-7)):
            w.arch(x,y,20,3.8,5)
    if stage>=11:
        w.tower(0,2,41,1.1,6)
        for k in range(16):
            a=math.tau*k/16
            x,y=17*math.cos(a),2+17*math.sin(a)
            w.cone('gold',x,y,25,4,.15,0,9)
        w.disk('gold',0,2,69,3.2,.3,28)
    if stage>=12:
        # celestial ring and city outposts, crystal-powered skyline
        for i in range(40):
            a=math.tau*i/40;x=22*math.cos(a);z=53+22*math.sin(a)
            w.box('gold',(x,2.1,z),(.58,.68,.64))
            if i%4==0:w.crystal(x,2.1,z,.75)
        for i in range(8):
            a=math.tau*i/8; x,y=35*math.cos(a),35*math.sin(a)
            w.crystal(x,y,17,.95)
            w.beam('gold',(x,y,10),(x,y,17),.27,.3)
    # To create animated ribbons, each has an independent glTF node (not merged with terrain).
    for k in range(8):
        mesh=Builder(); mesh.box(((-11+k*3.1),34.5,1.0),(.48,.18,1.1))
        w.special[f'WATER_FLOW_{k}']=('window',mesh.mesh('window'))
    if stage>=3:
        for k in range(9):
            mesh=Builder();mesh.cone(0,0,0,1.3,.3,0,8)
            w.special[f'SPARK_{k}']=('amethyst',mesh.mesh('amethyst'), (int(8*math.cos(k*1.25)),int(9*math.sin(k*1.25)),13+k))
    if stage>=6:
        for k in range(10):
            mesh=Builder();mesh.cone(0,0,0,1.1,.29,.19,8)
            w.special[f'LANTERN_{k}']=('gold',mesh.mesh('gold'),(int(22*math.cos(k*.63)),int(22*math.sin(k*.63)),12+k%6*3))
    if stage>=9:
        for k in range(3):
            mesh=Builder();mesh.cone(0,0,0,2.9,1.1,.35,10);mesh.box((0,0,1.2),(3.2,.22,.32))
            w.special[f'AIRSHIP_{k}']=('patina_copper',mesh.mesh('patina_copper'),(int(30*math.cos(k*2)),int(26*math.sin(k*2)),34+k*8))
    if stage>=12:
        mesh=Builder();mesh.cone(0,0,0,4.0,.6,0,12)
        w.special['CROWN_CRYSTAL']=('amethyst',mesh.mesh('amethyst'),(0,2,75))
    return w

def build_glb(stage):
    w=build_world(stage)
    scene=trimesh.Scene()
    for name,mb in w.parts.items():
        mesh=mb.mesh(name)
        if mesh is not None:scene.add_geometry(mesh,geom_name='Mat_'+name,node_name='Mat_'+name)
    for name,val in w.special.items():
        mat,mesh=val[:2];offset=val[2] if len(val)>=3 else (0,0,0)
        scene.add_geometry(mesh,geom_name=name,node_name=name,transform=trimesh.transformations.translation_matrix(offset))
    # Scale the entire world into Filament's default unit-cube camera target.
    # A shared root transform preserves all child node animation in source units.
    T=np.eye(4);T[:3,:3]*=(1.0/60.0);T[2,3]=-4.0-(23.0/60.0)
    scene.apply_transform(T)
    glb=trimesh.exchange.gltf.export_glb(scene)
    glb=embed_animations(glb,stage)
    p=STAGES/f'infinity_stage_{stage:02}.glb';p.write_bytes(glb)
    # Parse authored GLB JSON for correctness.
    jlen=int.from_bytes(glb[12:16],'little');j=json.loads(glb[20:20+jlen])
    return {'stage':stage,'bytes':len(glb),'meshes':len(j.get('meshes',[])),'nodes':len(j.get('nodes',[])),
      'triangles':sum(len(b.faces) for b in w.parts.values())+sum(len(v[1].faces) for v in w.special.values()),
      'animations':len(j.get('animations',[]))}

def embed_animations(glb,stage):
    """Add standards-compliant glTF2 animation clips to pre-built glb.
    Translation of mesh nodes is looped using LINEAR interpolation in glTF.
    A single clip named Living_Realm drives water ribbons and floating shards.
    """
    assert glb[:4]==b'glTF' and int.from_bytes(glb[4:8],'little')==2
    jlen,jtype=struct.unpack_from('<II',glb,12);assert jtype==0x4e4f534a
    doc=json.loads(glb[20:20+jlen]);offset=20+jlen
    blen,btype=struct.unpack_from('<II',glb,offset);assert btype==0x004e4942
    blob=bytearray(glb[offset+8:offset+8+blen]);assert len(blob)==blen
    def align():
        while len(blob)%4:blob.append(0)
    def accessor(arr,minmax=False):
        arr=np.asarray(arr,dtype='<f4');n=arr.shape[0];comp='SCALAR' if arr.ndim==1 else 'VEC3'
        align();start=len(blob);blob.extend(arr.tobytes())
        bv=len(doc.setdefault('bufferViews',[]))
        doc['bufferViews'].append({'buffer':0,'byteOffset':start,'byteLength':arr.nbytes})
        ac={'bufferView':bv,'componentType':5126,'count':n,'type':comp}
        if minmax:ac['min']=[float(arr.min())];ac['max']=[float(arr.max())]
        idx=len(doc.setdefault('accessors',[]));doc['accessors'].append(ac);return idx
    times=np.array([0,2,4,6,8],dtype=np.float32)
    ti=accessor(times,minmax=True)
    samplers=[];channels=[]
    for i,node in enumerate(doc['nodes']):
        name=node.get('name','')
        if not (name.startswith(('WATER_FLOW_','SPARK_','LANTERN_','AIRSHIP_')) or name=='CROWN_CRYSTAL'):continue
        matrix=node.pop('matrix',None)
        if matrix is not None:
            base=np.array(matrix[12:15],dtype=np.float32)
            scale=float(matrix[0]) # all generated transforms have uniform 1/60 scale
            node['translation']=[float(v) for v in base]
            node['rotation']=[0,0,0,1]
            node['scale']=[scale,scale,scale]
        else:
            base=np.array(node.get('translation',[0,0,0]),dtype=np.float32)
            scale=float(node.get('scale',[1,1,1])[0])
        if name.startswith('WATER_FLOW_'):
            displacement=np.array([0,-4,-8,-12,0],dtype=np.float32)
            a=np.array([base+np.array([0,0,v*scale]) for v in displacement],dtype=np.float32)
        elif name.startswith(('SPARK_','LANTERN_','AIRSHIP_')):
            num=int(name.split('_')[-1]);radius=1.7+num*.2 if name.startswith('SPARK_') else 5.0 if name.startswith('AIRSHIP_') else 2.8
            drift=1.9 if name.startswith('AIRSHIP_') else 0.7
            a=np.array([base + scale*np.array([radius*math.cos(t*math.tau/8+num),radius*math.sin(t*math.tau/8+num),math.sin(t*math.tau/4)*drift]) for t in times],dtype=np.float32)
        else:
            a=np.array([base+np.array([0,0,v*scale]) for v in [0,1,0,-1,0]],dtype=np.float32)
        oi=accessor(a)
        si=len(samplers);samplers.append({'input':ti,'output':oi,'interpolation':'LINEAR'})
        channels.append({'sampler':si,'target':{'node':i,'path':'translation'}})
    if channels:doc['animations']=[{'name':'Living_Realm','samplers':samplers,'channels':channels}]
    doc.setdefault('buffers',[{}])[0]['byteLength']=len(blob)
    jb=json.dumps(doc,separators=(',',':')).encode('utf8');jb+=b' '*((-len(jb))%4)
    align();head=struct.pack('<4sII',b'glTF',2,12+8+len(jb)+8+len(blob))
    return head+struct.pack('<II',len(jb),0x4e4f534a)+jb+struct.pack('<II',len(blob),0x004e4942)+blob

if __name__=='__main__':
    ap=argparse.ArgumentParser();ap.add_argument('--stage',type=int,default=-1);args=ap.parse_args()
    stages=range(13) if args.stage==-1 else [args.stage]
    rows=[]
    for stage in stages:
        row=build_glb(stage);rows.append(row);print(row,flush=True)
    (ASSETS/'asset_audit.json').write_text(json.dumps(rows,indent=2),encoding='utf8')
    print('Generated',len(rows),'GLBs, total',round(sum(r['bytes'] for r in rows)/1e6,2),'MB')
