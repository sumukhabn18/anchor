"""Add stage-gated local scenery to v36 masters; never repack old accessor IDs.
Run once on a copy of v36 worlds, then bake only newly added primitives.
"""
import json,struct,math,random,sys
from pathlib import Path
from build_world_districts import Master,Geometry,ground,bank,tree,roof,gate,bridge,pagoda
from bake_realm_colors_v36 import bake
TAU=math.tau

def save(m,path):
    m.doc['buffers'][0]['byteLength']=len(m.blob)
    m.doc.setdefault('extras',{})['anchorJourneyVersion']=37
    j=json.dumps(m.doc,separators=(',',':')).encode();j+=b' '*(-len(j)%4)
    path.write_bytes(struct.pack('<4s4I',b'glTF',2,28+len(j)+len(m.blob),len(j),0x4e4f534a)+j+struct.pack('<II',len(m.blob),0x004e4942)+m.blob)

def sakura(m):
    rng=random.Random(7737)
    g=Geometry()
    # Low, irregular stone outcrops and small dwarf plants on the initial shore.
    for x,y in [(-15,-9),(-11,-12),(-9,10),(10,-12),(17,-2),(16,9),(1,-15),(-16,1)]:
        z=ground(x,y);r=.40+rng.random()*.44
        g.ring('basalt',x,y,[(r,z-.08),(r*.87,z+.19),(r*.38,z+.47)],9,.76,rng.random())
        for i in range(3):
            a=i*TAU/3;x1=x+.65*math.cos(a);y1=y+.65*math.sin(a);z1=ground(x1,y1)
            g.ring('foliage',x1,y1,[(.20,z1),(.43,z1+.17),(.15,z1+.43)],9,.83)
    m.add(g,0,'V37 sanctuary shore and moss gardens',.05)
    g=Geometry()
    # Small pink flowering shrubs on both sides of the path, separate from large trees.
    for y in (-12,-9,-6,-3,0,3,6,9,12):
        x=6+.7*math.sin(y*.28)
        for side in (-1,1):
            xx=x+side*1.85; zz=ground(xx,y)
            g.ring('foliage',xx,y,[(.45,zz),(.58,zz+.26),(.22,zz+.58)],9,.82)
            for i in range(4):
                a=i*TAU/4;px=xx+.36*math.cos(a);py=y+.36*math.sin(a)
                g.ring('cherry',px,py,[(.10,zz+.31),(.22,zz+.44),(.05,zz+.55)],7)
    m.add(g,3,'V37 flowering avenue borders',.05)
    g=Geometry()
    # A new eastern garden terrace: extends actual built land, not merely camera zoom.
    cx,cy=21.6,-1.4;rx,ry=7.3,5.5;n=48
    for i in range(n):
        a=i*TAU/n;b=(i+1)*TAU/n
        def p(t,r,z):return(cx+rx*r*math.cos(t),cy+ry*r*math.sin(t),z)
        g.face('moss_stone',(cx,cy,.72),p(a,1,.72),p(b,1,.72))
        g.face('basalt',p(a,1,.72),p(a,.84,-2.5),p(b,.84,-2.5),p(b,1,.72))
    # The terrace has a winding stone promenade, grove and tea pavilion.
    for i in range(14):
        x=18.1+i*.67;y=cy+.72*math.sin(i*.33)
        g.box('sandstone',x,y,.76,.65,1.35,.13)
    for x,y in ((23.8,-4.7),(26.0,1.1),(21.4,2.1)):
        tree(g,x,y,.72,.62,rng)
    x,y=25.1,-1.2
    g.box('wood',x,y,.79,2.8,2.3,.25)
    for dx in (-1,1):
        for dy in (-.78,.78):g.rod('wood',(x+dx,y+dy,1.04),(x+dx,y+dy,2.55),.095)
    roof(g,x,y,2.58,1.7)
    m.add(g,8,'V37 eastern tea garden terrace and promenade',.05)

def accents(m,key):
    g=Geometry();stage=6;scale=1/70
    # Accents sit inside the existing central shelf, clear of the central landmark.
    if key=='sol':
        for x,y in ((-14,-19),(14,-19),(-14,19),(14,19)):
            g.box('sandstone',x,y,.15,2.1,2.1,.45);g.ring('sandstone',x,y,[(.7,.6),(.48,4.5),(.08,5.45)],4,1,.78)
            g.ring('gold',x,y,[(.12,4.6),(.52,5.06),(.08,5.58)],8)
        name='four carved sun obelisks'
    elif key=='jade':
        for x,y in ((-17,-12),(-9,-19),(10,-19),(18,-10)):
            g.ring('moss_stone',x,y,[(.8,.0),(.62,.48),(.42,.85)],9)
            g.rod('wood',(x,y,.85),(x,y,3),.14);g.box('window',x,y,2.55,.65,.65,.65);roof(g,x,y,3.2,.6)
        name='mountain trail lantern shrines'
    elif key=='chola':
        for x in (-12,12):
            for y in (-16,-12,-8):
                g.ring('sandstone',x,y,[(.85,.05),(.65,.32),(.58,.72)],12)
                g.ring('gold',x,y,[(.36,.72),(.16,1.9),(.5,2.05),(.36,2.2)],16)
                g.ring('window',x,y,[(.07,2.2),(.13,2.38),(.02,2.56)],8)
        name='bronze temple lamp procession'
    elif key=='emerald':
        rng=random.Random(37)
        for x,y in ((-20,-19),(20,-19),(-22,14),(22,14)):
            g.rod('wood',(x,y,.05),(x+.6,y,3.6),.22,.12)
            for i in range(9):
                a=i*TAU/9;z=3.6+rng.random()*.4
                g.face('foliage',(x+.6,y,z),(x+2.9*math.cos(a),y+2.9*math.sin(a),z-.6),(x+1.65*math.cos(a+.21),y+1.65*math.sin(a+.21),z+.12))
        name='canopy palms at the jungle entrances'
    elif key=='lotus':
        for x,y in ((-13,-15),(13,-15),(-18,7),(18,7)):
            g.ring('white_marble',x,y,[(1.2,-.1),(1.15,.36),(.98,.43)],20)
            for i in range(8):
                a=i*TAU/8
                g.face('cherry',(x,y,.65),(x+.8*math.cos(a-.22),y+.8*math.sin(a-.22),.72),(x+1.02*math.cos(a),y+1.02*math.sin(a),1.42),(x+.8*math.cos(a+.22),y+.8*math.sin(a+.22),.72))
            g.ring('gold',x,y,[(.45,.55),(.22,1.14),(.05,1.26)],12)
        name='four smaller lotus fountain sculptures'
    elif key=='arcane':
        for x,y in ((-15,-17),(15,-17),(-16,17),(16,17)):
            g.ring('basalt',x,y,[(1.1,.0),(.8,.3),(.62,1.1)],8)
            g.ring('amethyst',x,y,[(.08,1.1),(.61,2.3),(.34,3.05),(.03,3.65)],5,1,.21)
            for i in range(6):
                a=i*TAU/6;g.box('gold',x+1.35*math.cos(a),y+1.35*math.sin(a),.08,.20,.22,.17)
        name='arcane crystal study monuments'
    elif key=='moonlit':
        for x,y in ((-12,-13),(12,-13),(-12,17),(12,17)):
            g.ring('white_marble',x,y,[(1.4,.0),(1.3,.38),(1.1,.48)],18)
            g.ring('water',x,y,[(1,.5),(1,.53)],18)
            g.ring('window',x,y,[(.30,.5),(.23,.92),(.06,1.3)],8)
        name='moon reflection pools'
    elif key=='celestial':
        for x,y in ((-17,-19),(17,-19),(-17,19),(17,19)):
            g.ring('white_marble',x,y,[(1.1,0),(.85,.45),(.45,3.8),(.7,4.05)],10)
            g.ring('gold',x,y,[(.75,4.05),(.26,5),(.05,5.7)],8)
        name='celestial wayfinding spires'
    elif key=='skyglass':
        for x,y in ((-22,-24),(22,-24),(-22,25),(22,25)):
            for dx in (-.8,.8):
                g.ring('patina_copper',x+dx,y,[(.52,0),(.39,3.9),(.08,5.5)],5,.8,.3)
                g.ring('window',x+dx,y,[(.43,2.6),(.43,2.78)],5,.8,.3)
            g.rod('window',(x-.8,y,4),(x+.8,y,4),.09)
        name='luminous transit gateways'
    elif key=='bazaar':
        for y in (-23,-15,19,26):
            x=0
            for dx in (-2,2):g.rod('wood',(x+dx,y,0),(x+dx,y,3.5),.15)
            g.rod('gold',(-2,y,3.5),(2,y,3.5),.13)
            for xx in (-1.4,0,1.4):g.ring('window',xx,y,[(.05,2.6),(.35,2.92),(.05,3.25)],8)
        name='market street hanging lantern arches'
    else:
        for x,y in ((-19,-17),(19,-17),(-19,17),(19,17)):
            g.ring('basalt',x,y,[(1.25,0),(.94,.6),(.54,4.4)],8)
            g.ring('amethyst',x,y,[(.2,4.4),(.68,5.1),(.1,6.8)],6,1,.25)
            g.ring('gold',x,y,[(.85,4.4),(.85,4.56)],12)
        name='sentinel crystals of the eternal city'
    m.add(g,stage,'V37 '+name,scale)

if __name__=='__main__':
    root=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[1]/'app/src/main/assets/worlds'
    for path in sorted(root.glob('*/*_master.glb')):
        m=Master(path);key=path.parent.name
        if m.doc['extras'].get('anchorJourneyVersion')==37:continue
        if key=='sakura':sakura(m)
        else:accents(m,key)
        save(m,path);bake(path)
