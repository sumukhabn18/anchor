#!/usr/bin/env python3
"""Anchor World v26: original, textured PBR glTF environments for 11 realms.

No external copyrighted art. Builds coherent stage 0..12 glTF scenes with reusable
architectural motifs and landscape. Import GLBs into Blender for manual art direction.
Infinity Castle retains the separately authored v25 asset.
"""
import os, math, sys, json, copy, argparse, random
from pathlib import Path
import numpy as np
import trimesh
from trimesh.visual.material import PBRMaterial
from PIL import Image

HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE))
import generate_infinity_glbs as base

ASSETS=HERE.parent/'app/src/main/assets/worlds'
THEMES=[
 ('sakura','japanese',(172,137,122),(58,104,84),(156,56,61),(220,167,174),(22,89,110)),
 ('sol','meso',(175,120,70),(98,118,72),(112,62,51),(202,148,86),(54,126,145)),
 ('jade','chinese',(125,142,115),(65,130,100),(77,81,65),(194,101,70),(41,120,116)),
 ('chola','dravidian',(172,134,91),(85,135,96),(121,75,42),(183,136,74),(39,125,149)),
 ('emerald','jungle',(121,120,86),(39,111,62),(62,84,49),(101,155,68),(39,108,89)),
 ('lotus','lotus',(196,174,158),(71,142,135),(131,80,133),(226,156,183),(53,150,161)),
 ('arcane','academy',(126,122,139),(67,92,102),(67,66,123),(185,128,191),(60,126,184)),
 ('moonlit','gothic',(116,116,133),(48,92,83),(64,49,84),(190,142,97),(45,105,140)),
 ('celestial','sky',(179,184,178),(91,135,127),(72,119,154),(218,197,159),(91,180,205)),
 ('skyglass','modern',(119,139,145),(60,134,142),(58,83,103),(73,199,218),(31,135,194)),
 ('bazaar','bazaar',(174,139,111),(68,118,98),(131,71,83),(233,166,88),(33,133,155)),
 ('infinity','infinity',(99,99,133),(42,84,91),(75,51,122),(167,122,218),(51,114,170)),
]

# Every realm uses the same material roles for a consistent production pipeline.
# A material is separately texture-baked per visual style; glTF embeds textures.
def prepare_materials(t):
    name,style,stone,leaf,roof,accent,water=t
    tone={
      'sandstone':(stone,'stone',.03,.89),
      'basalt':(tuple(max(15,int(c*.50)) for c in stone),'stone',.02,.96),
      'white_marble':(tuple(min(244,int(c*.85+60)) for c in stone),'marble',.01,.60),
      'slate_roof':(roof,'roof',.08,.52),
      'patina_copper':(accent,'roof',.48,.38),
      'gold':((193,148,72) if style!='modern' else (112,193,218),'metal',.77,.31),
      'wood':((93,66,45) if style not in ('gothic','modern') else (62,67,79),'wood',.0,.83),
      'moss_stone':(leaf,'moss',.0,.94),
      'water':(water,'water',.18,.27),
      'window':((255,191,118) if style in ('japanese','dravidian','meso','bazaar') else (95,208,228),'glow',.12,.33),
      'amethyst':((159,97,228) if style in ('arcane','gothic') else (120,186,199),'glow',.12,.30),
      'cherry':((222,144,166) if style=='japanese' else tuple(min(235,int(v*.72+80)) for v in leaf),'moss',.0,.83),
      'foliage':(leaf,'moss',.0,.94),
      'cloud':((175,194,201),'glow',.0,1.0),
    }
    texdir=HERE/'realm_textures'/name;texdir.mkdir(parents=True,exist_ok=True)
    mats={}
    for key,(color,kind,metal,rough) in tone.items():
        image=base.texture(key+'_'+name,color,kind,n=256)
        image.save(texdir/(key+'.jpg'),quality=84,optimize=True)
        a=np.asarray(image.convert('L'),dtype=np.float32)/255
        dx=np.roll(a,-1,1)-np.roll(a,1,1)
        dy=np.roll(a,-1,0)-np.roll(a,1,0)
        s=9 if kind in ('stone','roof','moss') else 3
        n=np.stack([-dx*s,-dy*s,np.ones_like(a)],-1);n/=np.maximum(np.linalg.norm(n,axis=2,keepdims=True),1e-8)
        norm=Image.fromarray(np.uint8(np.clip(n*127.5+127.5,0,255)))
        mats[key]=PBRMaterial(name=f'{name}_{key}',baseColorTexture=image,normalTexture=norm,
          metallicFactor=metal,roughnessFactor=rough,doubleSided=True,
          emissiveFactor=([.95,.58,.23] if key=='window' else [.3,.16,.62] if key=='amethyst' else [0,0,0]))
    base.MAT=mats
    return mats

sphere_data={sub:trimesh.creation.icosphere(subdivisions=sub) for sub in (1,2)}
def ellipsoid(w,mat,pos,radii,sub=1):
    b=w.parts[mat];mesh=sphere_data[sub]
    vs=mesh.vertices*np.array(radii)[None,:]+np.array(pos)[None,:]
    idx=len(b.verts);b.verts.extend(vs.tolist());b.faces.extend((mesh.faces+idx).tolist())
    v=mesh.vertices
    b.uvs.extend(np.stack([np.arctan2(v[:,1],v[:,0])/(2*math.pi)+.5,np.arcsin(np.clip(v[:,2],-1,1))/math.pi+.5],-1).tolist())

def terrain(w,style,seed):
    rng=random.Random(seed)
    nx=58;ny=58;X=75;Y=68
    b=w.parts['moss_stone'];off=len(b.verts)
    for j in range(ny+1):
        y=Y*(2*j/ny-1)
        for i in range(nx+1):
            x=X*(2*i/nx-1)
            valley=math.exp(-(x*x+y*y)/520)
            mountain=11*(1-valley)**2+3.1*math.sin(x*.095+seed)*math.cos(y*.085)
            far=4.5*max(0,(y-17)/50)**1.4
            gentle= .48*math.sin(x*.32+seed)+.38*math.cos(y*.33)
            h=max(-2.5,mountain+far+gentle-.7)
            if x*x/32**2+y*y/28**2<1:h=min(1.8,h)*.14
            b.verts.append((x,y,h));b.uvs.append((i/9,j/9))
    for j in range(ny):
        for i in range(nx):
            a=off+j*(nx+1)+i;b.faces.extend([(a,a+1,a+nx+2),(a,a+nx+2,a+nx+1)])
    # Natural terrain fills the entire view: no plate, visible cliff edges or cone clouds.
    for i in range(24):
        a=i*2.399+seed;rr=45+(i%6)*4
        x=rr*math.cos(a);y=rr*math.sin(a)
        ellipsoid(w,'basalt',(x,y,6+2*math.sin(a)),(4.8,3.7,5.2),1)
        ellipsoid(w,'moss_stone',(x,y,9+2*math.sin(a)),(4.5,3.5,2.7),1)
    # Stone outcrops surround valley and waterfall, concealing flat geometry.
    for i in range(65):
        x=rng.uniform(-57,57);y=rng.uniform(-48,52)
        if abs(x)<20 and abs(y)<26:continue
        s=rng.uniform(.5,2.3)
        ellipsoid(w,'basalt',(x,y,-.2),(s*1.7,s*1.3,s*.7),1)


def river(w,seed):
    water=w.parts['water'];foam=w.parts['window'];n=72
    # Curved flowing stream crossing the environment, no circular low-poly ponds.
    for k in range(n):
        def xy(i,sgn):
            y=45-i*1.2;x=12*math.sin(y*.066+seed*.13)+sgn*(4.2+1.2*math.sin(y*.091));return (x,y,.05)
        a,b=xy(k,-1),xy(k,1);c,d=xy(k+1,1),xy(k+1,-1)
        water.quad(a,b,c,d,(2.,2.))
        if k%4==0:
            fa=(a[0],a[1],.065);fd=(d[0],d[1],.065)
            foam.quad(fa,(fa[0]+.20,fa[1],.065),(fd[0]+.20,fd[1],.065),fd)
    # A broad waterfall from cliffs into river, independent animated streams.
    w.box('basalt',(4,40,7),(19,8,15))
    for k in range(18):
        x=-4+k*.92
        mesh=base.Builder()
        mesh.quad((x,36.1,15.8),(x+.75,36.1,15.8),(x+.75,36.8,.4),(x,36.8,.4),(1,5))
        w.special[f'WATER_FLOW_{k}']=('water',mesh.mesh('water'))
    for i in range(14):
        a=i*math.tau/14
        ellipsoid(w,'white_marble',(4+math.cos(a)*6,39+math.sin(a)*2.1,.2),(.65,.32,.08),1)


def tree(w,x,y,s=1,flower=True,seed=0):
    # Wood trunk, twisting exposed branches, lobed blossom crowns and hanging foliage.
    w.cone('wood',x,y,0,5.5*s,.54*s,.31*s,12)
    rng=random.Random(1600+seed)
    for k in range(7):
        angle=k*math.tau/7+.2;reach=(2.8+rng.random()*1.5)*s
        start=(x,y,3.8*s);end=(x+math.cos(angle)*reach,y+math.sin(angle)*reach,(5.1+rng.random()*1.8)*s)
        w.beam('wood',start,end,.13*s,.24*s)
        mat='cherry' if flower else 'foliage'
        ellipsoid(w,mat,end,(2.3*s,1.9*s,1.3*s),2)
        ellipsoid(w,mat,(end[0]+.8*s,end[1]+.3*s,end[2]+.65*s),(1.35*s,1.25*s,.9*s),1)

def roof(w,x,y,z,width,depth,mat='slate_roof',style='japanese',slope=1.25):
    """Four-sided upturned eaves with curved roof planes and under-eave rafters."""
    b=w.parts[mat]
    nx=15;ny=7
    for sign in (-1,1):
        for i in range(nx):
            x0=x-width*.53+width*1.06*i/nx;x1=x-width*.53+width*1.06*(i+1)/nx
            def point(xx,t):
                yy=y+sign*(.05+depth*.59*t)
                corner=abs((xx-x)/(width*.53))
                rise=slope*(1-t)**.70+.43*(corner**4)*(t**4)
                return (xx,yy,z+rise)
            for j in range(ny):
                t0=j/ny;t1=(j+1)/ny
                b.quad(point(x0,t0),point(x1,t0),point(x1,t1),point(x0,t1),(1,1))
    # layered fascia and ridges
    for sign in (-1,1):
        w.beam('wood',(x-width*.53,y+sign*depth*.60,z+.45),(x+width*.53,y+sign*depth*.60,z+.45),.15,.19)
    for k in range(-6,7):
        xx=x+width*.49*k/6
        w.beam('gold',(xx,y-depth*.57,z+.55),(xx,y+depth*.57,z+.55),.024,.024)
    w.beam('patina_copper',(x-width*.54,y,z+slope+.07),(x+width*.54,y,z+slope+.07),.13,.13)

def building(w,x,y,z=0,s=1,style='japanese',levels=1,hero=False):
    if style=='meso' or style=='jungle':
        # stepped ziggurat with authentic-looking tiering rather than conical roofs
        tiers=(8 if hero else 4)
        for i in range(tiers):
            shrink=1-i/(tiers+2)
            length=(17 if hero else 8)*s*shrink
            w.box('sandstone',(x,y,z+i*1.15*s+.55*s),(length,length,1.1*s))
            w.box('basalt',(x,y,z+i*1.15*s+1.13*s),(length+.12*s,length+.12*s,.10*s))
            for j in range(8):
                xx=x-length*.41+j*length*.117
                w.box('white_marble',(xx,y-length*.503,z+i*1.15*s+.65*s),(.10*s,.09*s,.65*s))
        for k in range(tiers*3):
            step=.85*s;x0=x-step*1.3+(k%3)*step*1.3
            w.box('white_marble',(x0,y-(8 if hero else 4)*s*.55,z+.11+k*.39*s),(1.1*s,.7*s,.17*s))
        return
    if style=='dravidian':
        # Shrinking Dravidian gopuram tower with columned ornament tiers.
        tiers=7 if hero else 3
        for i in range(tiers):
            k=1-i/(tiers*1.26);ww=(15 if hero else 7)*s*k;dd=8.7*s*k
            zz=z+i*2.1*s
            w.box('sandstone',(x,y,zz+s),(ww,dd,2*s))
            w.box('gold',(x,y,zz+2*s),(ww+.6*s,dd+.45*s,.24*s))
            for a in range(8):
                xx=x-ww*.43+ww*.86*a/7
                w.box('white_marble',(xx,y-dd*.51,zz+1.3*s),(.18*s,.26*s,1.1*s))
        w.cone('gold',x,y,z+tiers*2.1*s,2.5*s,.85*s,.10*s,14)
        return
    if style=='modern':
        ht=(29 if hero else 10)*s;ww=(12 if hero else 4)*s
        w.box('basalt',(x,y,z+ht*.5),(ww,ww*.67,ht))
        w.box('window',(x,y-ww*.36,z+ht*.52),(ww*.91,.08,ht*.85))
        for k in range(int(ht/.8)):
            w.box('gold',(x,y-ww*.37,z+.5+k*.8*s),(ww*.92,.09,.055*s))
        for k in range(8):
            w.box('white_marble',(x-ww*.49+k*ww/7,y-ww*.38,z+ht*.5),(.08,.08,ht*.85))
        roof(w,x,y,z+ht,ww,ww*.7,mat='patina_copper',slope=.45)
        return
    if style in ('gothic','academy','sky','infinity'):
        ht=(28 if hero else 8)*s
        w.box('white_marble',(x,y,z+ht*.5),(7*s,6*s,ht))
        for k in range(4):
            for a in (-1,1):
                xx=x+a*3.6*s
                w.box('basalt',(xx,y-2.5*s,z+ht*.16+k*ht*.18),(.35*s,.4*s,2*s))
                w.box('window',(x+a*2*s,y-3.04*s,z+ht*.18+k*ht*.18),(.85*s,.11*s,1.5*s))
        w.cone('slate_roof',x,y,z+ht,(11 if hero else 6)*s,5.5*s,.05*s,12)
        for a in (-1,1):
            w.cone('patina_copper',x+a*3.0*s,y-2.6*s,z+ht*.75,7*s,.60*s,.02*s,12)
        return
    if style=='lotus':
        w.disk('white_marble',x,y,z,7*s,1*s,36)
        w.cone('gold',x,y,z+1*s,(9 if hero else 5)*s,2*s,.4*s,16)
        for i in range(14):
            a=i*math.tau/14
            cx=x+math.cos(a)*4*s;cy=y+math.sin(a)*4*s
            ellipsoid(w,'cherry',(cx,cy,z+2.4*s),(1.0*s,1.5*s,3.0*s),1)
        return
    # Japanese / Chinese / bazaar roof architecture with textured curved tile roof.
    floors=(4 if hero else 1+int(levels>1))
    size=(12 if hero else 5.9)*s
    w.box('basalt',(x,y,z+.42*s),(size*1.18,size*.89,.84*s))
    for i in range(floors):
        z0=z+.84*s+i*(3.1*s)
        f=max(.60,1-i*.12)
        w.box('white_marble',(x,y,z0+1.3*s),(size*f,size*.69*f,2.65*s))
        w.box('wood',(x,y,z0+2.72*s),(size*1.16*f,size*.80*f,.18*s))
        for a in range(7):
            xx=x+size*f*(-.42+a*.14)
            for yy in (y-size*.355*f,y+size*.355*f):
                w.box('wood',(xx,yy,z0+1.3*s),(.15*s,.15*s,2.5*s))
                if a%2==1:w.box('window',(xx,yy-.14*s,z0+1.4*s),(.58*s,.055*s,1.30*s))
        roof(w,x,y,z0+2.85*s,size*1.25*f,size*.93*f,mat='slate_roof' if style!='bazaar' else 'patina_copper',slope=1.55*s)
    if hero:
        w.cone('gold',x,y,z+.85*s+floors*3.1*s,2.5*s,.33*s,0,12)


def torii(w,x,y,z=0,s=1):
    for sx in (-3.1,3.1):
        w.cone('wood',x+sx*s,y,z,7.7*s,.43*s,.36*s,10)
        w.box('gold',(x+sx*s,y,z+7.6*s),(.9*s,.9*s,.25*s))
    w.box('slate_roof',(x,y,z+7.4*s),(9.6*s,1.0*s,.57*s))
    w.box('wood',(x,y,z+5.7*s),(7.3*s,.48*s,.36*s))
    w.box('patina_copper',(x,y,z+7.86*s),(10*s,1.1*s,.24*s))


def lights(w,seed,style,stage):
    # Glowing lanterns and optional petals are individual animated glTF nodes.
    rng=random.Random(seed)
    if stage>=6:
        # Stage six must add a clearly visible illumination district in EVERY realm.
        for xx,yy in ((-18,-13),(18,-13),(-18,14),(18,14),(0,30)):
            w.cone('gold',xx,yy,0,4.4,.27,.15,12)
            ellipsoid(w,'window',(xx,yy,4.9),(.54,.54,.78),1)
            ellipsoid(w,'gold',(xx,yy,5.55),(.38,.38,.13),1)
    if style in ('japanese','chinese','bazaar','dravidian','lotus'):
        for k in (range(5,15) if stage>=6 else range(5)):
            x=rng.uniform(-27,27);y=rng.uniform(-18,18)
            w.cone('wood',x,y,0,3.3,.16,.14,8)
            ellipsoid(w,'window',(x,y,3.7),(.38,.38,.58),1)
            w.box('gold',(x,y,4.25),(.65,.65,.12))
    if stage<6 and style in ('japanese','lotus','arcane'):
        for k in range(20):
            b=base.Builder();b.box((0,0,0),(.22,.37,.09))
            w.special[f'SPARK_{k}']=('cherry',b.mesh('cherry'),(rng.randint(-30,30),rng.randint(-30,25),rng.randint(3,12)))
    if stage>=6 and style in ('academy','gothic','sky','modern','bazaar','infinity'):
        for k in range(8):
            b=base.Builder();b.box((0,0,0),(.4,.6,.8))
            w.special[f'AIRSHIP_{k}']=('amethyst',b.mesh('amethyst'),(rng.randint(-27,27),rng.randint(-25,25),rng.randint(15,30)))


def build(stage,theme_index):
    name,style,*_=THEMES[theme_index];seed=190+theme_index*23
    w=base.World();terrain(w,style,seed);river(w,seed)
    w.stage_marks=[]
    def mark(i):
        w.stage_marks.append((i,{name:(len(b.verts),len(b.faces)) for name,b in w.parts.items()},set(w.special)))
    # Natural landscape is abundant from stage zero, unlike bare first-stage floating platforms.
    rng=random.Random(seed)
    for i in range(54):
        x=rng.uniform(-54,54);y=rng.uniform(-42,45)
        if (abs(x)<17 and abs(y)<15) or (abs(x)<13 and y>27):continue
        s=rng.uniform(.48,.95)
        if i%3==0:tree(w,x,y,s,flower=style in ('japanese','lotus'),seed=i+seed)
        else:
            w.cone('wood',x,y,0,5.3*s,.31*s,.21*s,8)
            for j in range(3):ellipsoid(w,'foliage',(x+(j-1)*.9*s,y,4.8*s+j*.45*s),(1.6*s,1.4*s,2.1*s),1)
    # Existing distant landmarks frame the valley even before the player's city
    # is built. These are scenery, never free construction progress.
    building(w,-45,32,3,.48,style,levels=2)
    building(w,45,34,3,.42,style,levels=1)
    lights(w,seed,style,0)
    if style=='infinity':
        for k in range(35):
            mesh=base.Builder();mesh.cone(0,0,0,1.0+.05*(k%5),.28,.10,8)
            a=k*math.tau/35;rr=18+(k%5)*5
            w.special[f'SPARK_{k}']=('amethyst',mesh.mesh('amethyst'),
                (int(rr*math.cos(a)),int(rr*math.sin(a)),7+k%9))
    mark(0)
    if stage>=1:
        # Path network: textured stone slabs, bridge railing, lamps.
        for i in range(46):
            x=(i%2)*.1-.05; y=-32+i*1.36
            w.box('sandstone',(x,y,.16),(3.0,1.06,.25))
            for xx in (-1.6,1.6):
                if i%4==0:w.box('gold',(xx,y,.44),(.12,.12,.55))
        if style=='japanese':torii(w,0,-25,0,.84)
        else:w.arch(0,-25,0,7,6)
    mark(1)
    if stage>=2:
        for i in range(11):
            x= (i-5)*2.9
            w.box('white_marble',(x,27,.18),(2.1,6.5,.35))
            if i%2==0:w.box('wood',(x,27,.42),(.17,6.4,.22))
    mark(2)
    if stage>=3:
        for i in range(26):
            x=rng.uniform(-34,34);y=rng.uniform(-23,28)
            if abs(x)<8 and abs(y)<11:continue
            ellipsoid(w,'cherry' if style=='japanese' else 'foliage',(x,y,1.9),(.8,.7,1.3),1)
    mark(3)
    if stage>=4:
        for i in range(12):
            a=math.tau*i/12;r=25+((i%3)-1)*2
            x=math.cos(a)*r;y=math.sin(a)*r
            building(w,x,y,.55,.60+(i%3)*.08,style,levels=1)
    mark(4)
    if stage>=5:
        building(w,0,4,0,1.1,style,hero=True)
        for x,y in ((-16,6),(16,6)):
            building(w,x,y,0,.7,style,levels=2)
    mark(5)
    if stage>=6:lights(w,seed,style,stage)
    mark(6)
    if stage>=7:
        for i in range(7):
            a=math.tau*i/7;x=38*math.cos(a);y=38*math.sin(a)
            w.archbridge((x,y,4.0),(.65*x,.65*y,2.2),height=3.3,width=1.6)
    mark(7)
    if stage>=8:
        for i in range(12):
            a=i*math.tau/12+.1;r=38
            building(w,math.cos(a)*r,math.sin(a)*r,1,.50,style,levels=1+i%2)
    mark(8)
    if stage>=9:
        for x,y in ((-32,8),(32,8),(-20,30),(20,30)):
            building(w,x,y,1,.60,style,levels=2)
    mark(9)
    if stage>=10:
        building(w,0,4,13,1.0,style,hero=(style!='meso'))
        for x in (-11,11):w.cone('gold',x,4,11,5,.45,.14,14)
    mark(10)
    if stage>=11:
        for i in range(9):
            a=i*math.tau/9
            ellipsoid(w,'amethyst',(14*math.cos(a),14*math.sin(a)+4,19),(1.2,1.2,3),1)
    mark(11)
    if stage>=12:
        for i in range(12):
            a=i*math.tau/12
            w.cone('gold',38*math.cos(a),38*math.sin(a),0,10,.35,.15,12)
        if style=='japanese':torii(w,0,-35,0,1.3)
        if style=='infinity':
            for k in range(30):
                a=k*math.tau/30
                cx=20*math.cos(a);cy=20*math.sin(a)+4
                ellipsoid(w,'amethyst',(cx,cy,28+13*math.sin(a)),(.30,.30,.8),1)
            mesh=base.Builder();mesh.cone(0,0,0,4,.65,.05,14)
            w.special['CROWN_CRYSTAL']=('amethyst',mesh.mesh('amethyst'),(0,4,49))
    # In all stages, water & drifting petals are active animations.
    mark(12)
    return w



def pack_jpeg_glb(data,quality=79):
    """Repack GLB bufferViews, changing embedded PNGs to JPEGs.

    This keeps the same 3D geometry, accessors and animations but reduces
    256px material textures and normal maps considerably for Android.
    """
    import io,struct
    if data[:4]!=b'glTF':return data
    jlen=struct.unpack_from('<I',data,12)[0]
    j=json.loads(data[20:20+jlen]);bo=20+jlen
    blen=struct.unpack_from('<I',data,bo)[0];old=data[bo+8:bo+8+blen]
    image_views={im['bufferView']:im for im in j.get('images',[]) if 'bufferView' in im}
    new=bytearray()
    for idx,bv in sorted(enumerate(j['bufferViews']),key=lambda x:x[1].get('byteOffset',0)):
        off=bv.get('byteOffset',0);length=bv['byteLength'];piece=old[off:off+length]
        if idx in image_views and image_views[idx].get('mimeType')=='image/png':
            try:
                im=Image.open(io.BytesIO(piece)).convert('RGB')
                out=io.BytesIO();im.save(out,format='JPEG',quality=quality)
                piece=out.getvalue();image_views[idx]['mimeType']='image/jpeg'
            except Exception as exc:print('JPEG conversion skipped:',exc)
        while len(new)%4:new.append(0)
        bv['byteOffset']=len(new);bv['byteLength']=len(piece);new.extend(piece)
    while len(new)%4:new.append(0)
    j['buffers'][0]['byteLength']=len(new)
    jb=json.dumps(j,separators=(',',':')).encode();jb+=b' '*(-len(jb)%4)
    return b'glTF'+struct.pack('<I',2)+struct.pack('<I',12+8+len(jb)+8+len(new))+struct.pack('<II',len(jb),0x4e4f534a)+jb+struct.pack('<II',len(new),0x004e4942)+new


def tag_stage_extras(data, special_stage):
    import struct
    n=struct.unpack_from('<I',data,12)[0]
    j=json.loads(data[20:20+n]);off=20+n
    blen=struct.unpack_from('<I',data,off)[0];binary=data[off+8:off+8+blen]
    for node in j['nodes']:
        name=node.get('name','')
        if name.startswith('STAGE_'):
            st=int(name[6:8]);node['extras']={'anchorStage':st}
        elif name.startswith('DECOR_'):
            decor=int(name[6]);node['extras']={'anchorStage':4,'anchorDecorBit':decor}
        elif name in special_stage:
            node['extras']={'anchorStage':special_stage[name]}
    jb=json.dumps(j,separators=(',',':')).encode();jb+=b' '*(-len(jb)%4)
    return b'glTF'+struct.pack('<I',2)+struct.pack('<I',12+8+len(jb)+8+len(binary))+struct.pack('<II',len(jb),0x4e4f534a)+jb+struct.pack('<II',len(binary),0x004e4942)+binary



def decoration_world(bit,style):
    w=base.World()
    if bit==0: # sacred tree grove
        for x,y in ((27,-16),(30,-20),(24,-20)):
            tree(w,x,y,.85,flower=style in ('japanese','lotus'),seed=int(x*10+y))
    elif bit==1: # lantern promenade
        for i in range(9):
            x=(-1 if i%2 else 1)*4.8;y=-24+i*5.5
            w.cone('wood',x,y,0,4.2,.14,.12,8)
            ellipsoid(w,'window',(x,y,4.4),(.45,.45,.65),1)
            w.box('gold',(x,y,5.1),(.65,.65,.16))
    elif bit==2: # garden pavilion
        building(w,-25,-7,0,.72,style,levels=2)
    elif bit==3: # lotus pools
        for x,y in ((23,14),(29,17)):
            w.disk('water',x,y,.25,5.4,.10,32)
            for i in range(8):
                a=i*math.tau/8
                ellipsoid(w,'cherry',(x+math.cos(a)*3,y+math.sin(a)*3,.64),(.6,.9,.25),1)
    elif bit==4: # royal fountain
        w.disk('white_marble',-22,16,.6,5.6,1.2,32)
        w.disk('water',-22,16,1.85,4.9,.08,32)
        w.cone('gold',-22,16,1.9,5,.7,.15,18)
    elif bit==5: # festival banners
        for x,y in ((-14,-20),(14,-20),(-14,18),(14,18)):
            w.cone('wood',x,y,0,10,.13,.13,8)
            w.box('patina_copper',(x+1.1,y,8.2),(2.4,.09,1.7))
    elif bit==6: # crystal observatory
        w.disk('white_marble',28,2,.8,5.5,1,28)
        w.cone('basalt',28,2,1.8,9,4.6,2,18)
        ellipsoid(w,'amethyst',(28,2,12.9),(2.1,2.1,3.7),2)
    else: # maze garden
        for ring in range(3):
            r=3.5+ring*2.3
            for k in range(19):
                a=math.tau*k/20
                w.box('foliage',(-28+r*math.cos(a),-28+r*math.sin(a),.8),(.7,.7,1.5))
    return w

def build_master(index):
    w=build(12,index);scene=trimesh.Scene()
    marks=w.stage_marks
    assert [k for k,_,_ in marks]==list(range(13)),[k for k,_,_ in marks]
    prev={name:(0,0) for name in w.parts}
    special_stage={}
    for st,counts,sp_keys in marks:
        for name,src in w.parts.items():
            v0,f0=prev[name];v1,f1=counts[name]
            if f1>f0:
                b=base.Builder()
                b.verts=src.verts[v0:v1]
                b.uvs=src.uvs[v0:v1]
                b.faces=[[a-v0,b-v0,c-v0] for a,b,c in src.faces[f0:f1]]
                mesh=b.mesh(name)
                scene.add_geometry(mesh,geom_name=f'STAGE_{st:02d}_Mat_{name}',node_name=f'STAGE_{st:02d}_Mat_{name}')
            prev[name]=(v1,f1)
        for n in sp_keys:
            if n not in special_stage:special_stage[n]=st
    for name,val in w.special.items():
        mat,mesh=val[:2];off=val[2] if len(val)>2 else (0,0,0)
        scene.add_geometry(mesh,geom_name=name,node_name=name,transform=trimesh.transformations.translation_matrix(off))
    for decor in range(8):
        d=decoration_world(decor,THEMES[index][1])
        for name,b in d.parts.items():
            mesh=b.mesh(name)
            if mesh is not None:
                gname=f'DECOR_{decor}_Mat_{name}'
                scene.add_geometry(mesh,geom_name=gname,node_name=gname)
    T=np.eye(4);T[:3,:3]*=1/70;T[2,3]=-4.-8/70;scene.apply_transform(T)
    glb=trimesh.exchange.gltf.export_glb(scene)
    glb=base.embed_animations(glb,12)
    glb=tag_stage_extras(glb,special_stage)
    glb=pack_jpeg_glb(glb)
    name=THEMES[index][0];target=ASSETS/name;target.mkdir(parents=True,exist_ok=True)
    path=target/f'{name}_master.glb';path.write_bytes(glb)
    jlen=int.from_bytes(glb[12:16],'little');j=json.loads(glb[20:20+jlen])
    return dict(realm=name,bytes=len(glb),meshes=len(j['meshes']),nodes=len(j['nodes']),animationChannels=sum(len(a['channels']) for a in j.get('animations',[])),triangles=sum(len(b.faces) for b in w.parts.values()),stageNodes=sum('anchorStage' in node.get('extras',{}) for node in j['nodes']))

def write_glb(index,stage):
    w=build(stage,index);scene=trimesh.Scene()
    for name,b in w.parts.items():
        mesh=b.mesh(name)
        if mesh is not None: scene.add_geometry(mesh,geom_name='Mat_'+name,node_name='Mat_'+name)
    for name,v in w.special.items():
        mat,mesh=v[:2];off=v[2] if len(v)>2 else (0,0,0)
        scene.add_geometry(mesh,geom_name=name,node_name=name,transform=trimesh.transformations.translation_matrix(off))
    # The historical ModelViewer orbit uses a world centred around (0,0,-4).
    T=np.eye(4);T[:3,:3]*=1/70;T[2,3]=-4.-8/70
    scene.apply_transform(T)
    glb=trimesh.exchange.gltf.export_glb(scene)
    glb=base.embed_animations(glb,stage)
    glb=pack_jpeg_glb(glb)
    name=THEMES[index][0]
    target=ASSETS/name;target.mkdir(parents=True,exist_ok=True)
    path=target/f'{name}_stage_{stage:02}.glb';path.write_bytes(glb)
    jlen=int.from_bytes(glb[12:16],'little');j=json.loads(glb[20:20+jlen])
    return dict(realm=name,stage=stage,bytes=len(glb),meshes=len(j.get('meshes',[])),animations=len(j.get('animations',[])),nodes=len(j.get('nodes',[])),triangles=sum(len(b.faces) for b in w.parts.values()))

if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--realm',default='all');p.add_argument('--stage',type=int,default=-1)
    args=p.parse_args();rs=range(len(THEMES)) if args.realm=='all' else [next(i for i,t in enumerate(THEMES) if t[0]==args.realm)]
    stages=range(13) if args.stage<0 else [args.stage]
    rows=[]
    for r in rs:
        print('Building',THEMES[r][0],flush=True);prepare_materials(THEMES[r])
        if args.stage<0:
            result=build_master(r);rows.append(result);print('  master:',round(result['bytes']/1e6,2),'MB',result['stageNodes'],'staged nodes',flush=True)
        else:
            result=write_glb(r,args.stage);rows.append(result);print('  stage',args.stage,round(result['bytes']/1e6,2),'MB',flush=True)
    (ASSETS/'v26_asset_audit.json').write_text(json.dumps(rows,indent=2))
    print('Done',len(rows),'assets',round(sum(row['bytes'] for row in rows)/1e6),'MB',flush=True)
