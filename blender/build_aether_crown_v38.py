"""Build an original staged, animated GLB for the hidden 13th Aether Crown realm.

No Blender executable is required: author glTF2 meshes and scene animation with the
existing production mesh writer. The 3 inspiration images are art direction only;
no image or copyrighted model is embedded. Distinct suspended city sections:
steam/airship harbor, marble cliffside waterfalls, and a golden sky citadel.
"""
from pathlib import Path
import sys, math, random
from build_world_districts import Master, Geometry, roof
from bake_realm_colors_v36 import bake

S,C=math.sin,math.cos
TAU=math.tau
RNG=random.Random(381371)


def land(g, cx,cy,rx,ry,h,depth, mat, phase):
    steps=64
    def p(a,rr,z):
        wave=1+.04*S(5*a+phase)+.028*C(9*a+.5*phase)
        return (cx+rx*rr*C(a)*wave,cy+ry*rr*S(a)*wave,z)
    for j in range(steps):
        a=j*TAU/steps;b=(j+1)*TAU/steps
        # Whole top is distinct geological shape, not the old circular v23 island.
        g.face(mat,(cx,cy,h),p(a,1,h),p(b,1,h))
        g.face('sandstone',p(a,1,h),p(b,1,h),p(b,.96,h-.65),p(a,.96,h-.65))
        g.face('basalt',p(a,.96,h-.65),p(b,.96,h-.65),p(b,.80,h-depth*.54),p(a,.80,h-depth*.54))
        g.face('moss_stone',p(a,.80,h-depth*.54),p(b,.80,h-depth*.54),p(b,.39,h-depth),p(a,.39,h-depth))
    for j in range(16):
        a=j*TAU/16+.09
        x=cx+rx*.76*C(a);y=cy+ry*.76*S(a)
        g.ring('sandstone',x,y,[(1.2,h-.3),(.86,h+.23),(.46,h+.50)],7,.6,.32)


def steps(g,x,y,z,width=9,direction=1):
    for k in range(9):
        g.box('sandstone',x,y+direction*(k*1.2),z+.21*k,width-k*.45,2,.28)
        if k%2==0:
            for dx in (-1,1):g.ring('gold',x+dx*(width/2+1),y+direction*k*1.2,[(.16,z+.21*k),(.16,z+.21*k+.38)],8)


def dome(g,x,y,z,r=3,h=3,bronze=True):
    g.ring('white_marble',x,y,[(r+.75,z),(r+.7,z+.45),(r+.45,z+.62)],24)
    for i in range(12):
        a=i*TAU/12
        xx=x+(r*.85)*C(a); yy=y+(r*.85)*S(a)
        g.rod('gold',(xx,yy,z+.65),(xx,yy,z+h*.62),.12)
    g.ring('sandstone',x,y,[(r,z+.6),(r,z+h*.70)],20)
    if bronze:
        profile=[]
        for i in range(12):
            t=i/11
            profile.append((r*.97*math.sqrt(max(.007,1-t*t)),z+h*.70+h*.74*t))
        g.ring('patina_copper',x,y,profile,32)
        g.ring('gold',x,y,[(.11,z+h*1.43),(.35,z+h*1.56),(.08,z+h*1.87)],12)
    else:
        g.ring('gold',x,y,[(r,z+h*.67),(r*.92,z+h*.95),(.54*r,z+h*1.38),(.07,z+h*1.65)],24)
    for i in range(9):
        a=i*TAU/9
        xx=x+(r+.1)*C(a);yy=y+(r+.1)*S(a)
        g.box('window',xx,yy,z+h*.26,.46,.40,.75)


def soaring_tower(g,x,y,z,h=22,r=2.7):
    g.ring('white_marble',x,y,[(r*1.32,z),(r,z+1.8),(r*.82,z+h*.8),(r*.89,z+h)],12)
    for level in range(5):
        zz=z+1.7+level*h*.15
        g.ring('gold',x,y,[(r*1.04,zz),(r*1.05,zz+.23)],12)
        for i in range(8):
            a=i*TAU/8;dx=r*.91*C(a);dy=r*.91*S(a)
            g.box('window',x+dx,y+dy,zz+.55,.50,.32,1.05)
    g.ring('gold',x,y,[(r*.89,z+h),(r*.75,z+h+1.2),(.07,z+h+6)],10)


def sky_bridge(g,x0,y0,z0,x1,y1,z1,width=3.4):
    length=math.hypot(x1-x0,y1-y0)
    dx=(x1-x0)/length;dy=(y1-y0)/length
    nx=-dy;ny=dx
    n=max(6,int(length/2.6))
    for i in range(n):
        t0=i/n;t1=(i+1)/n
        def pos(t,side,up=0):
            return (x0+(x1-x0)*t+side*nx*width*.5,
                    y0+(y1-y0)*t+side*ny*width*.5,
                    z0+(z1-z0)*t +.6*S(t*math.pi) +up)
        g.face('sandstone',pos(t0,-1),pos(t1,-1),pos(t1,1),pos(t0,1))
        if i%2==0:
            for side in (-1,1):
                g.rod('gold',pos(t0,side,.13),pos(t0,side,2.0),.12)
                g.rod('wood',pos(t0,side,1.9),pos(t1,side,1.9),.09)


def waterfall(g,x,y,z,w=2.5,h=10):
    for i in range(12):
        t0=i/12;t1=(i+1)/12
        ripple=.18*S(i*.75)
        def p(t,side):return (x+side*(w*.5+ripple*t),y+.5*S(t*math.pi),z-h*t)
        g.face('water',p(t0,-1),p(t0,1),p(t1,1),p(t1,-1))
        for j in range(4):
            u=-.37+j*.22
            g.rod('window',p(t0,u),p(t1,u),.055)


def machinery(g,x,y,z=2):
    # Industrial spoked turbine and pressure pipes; not generic fantasy towers.
    g.ring('basalt',x,y,[(4,z),(4.2,z+.75),(3.9,z+1.25)],20)
    for i in range(8):
        a=i*TAU/8
        px=x+3*C(a);py=y+3*S(a)
        g.ring('patina_copper',px,py,[(.45,z+.6),(.32,z+5),(.28,z+5.4)],8)
    for k in range(7):
        a=k*TAU/7;px=x+2*C(a);py=y+2*S(a)
        g.rod('gold',(px,py,z+1.1),(px,py,z+4.5),.17)
    g.ring('gold',x,y,[(.75,z+1.2),(.45,z+5),(.1,z+5.75)],12)


def propeller(g,x,y,z,r=3):
    g.ring('gold',x,y,[(.32,z-.4),(.38,z+.5)],16)
    for i in range(7):
        a=i*TAU/7
        def p(r,t):return (x+r*C(t),y+r*S(t),z+.15*r/3)
        g.face('patina_copper',p(.5,a),p(r,a-.12),p(r*.78,a+.27),p(.9,a+.48))


def skyship(g,x,y,z, length=14):
    # Ornate suspended gondola and dynamically bobbing hull.
    n=18
    rx=length*.5; ry=length*.20; rz=length*.21
    segs=16
    for j in range(segs):
        a=math.pi*j/segs;b=math.pi*(j+1)/segs
        for i in range(n):
            t=i*TAU/n;u=(i+1)*TAU/n
            def p(v,w):return (x+rx*C(v),y+ry*S(v)*C(w),z+rz*S(v)*S(w))
            g.face('patina_copper',p(a,t),p(b,t),p(b,u),p(a,u))
    for xx in (-rx*.33,rx*.33):
        g.rod('gold',(x+xx,y,z-rz*.85),(x+xx,y,z-rz*1.65),.13)
    g.box('wood',x,y,z-rz*1.98,length*.40,length*.21,1.8)
    g.box('gold',x,y,z-rz*2,length*.45,length*.24,.33)
    for xx in (-rx*.2,0,rx*.2):
        g.box('window',x+xx,y-ry*.48,z-rz*1.6,.6,.15,.7)
    propeller(g,x+rx+1.2,y,z,1.8)


def ring_vertical(g,x,y,z,r=18,thick=.55,tilt=0):
    n=96
    for i in range(n):
        a=i*TAU/n;b=(i+1)*TAU/n
        def p(angle):return (x+r*C(angle),y+tilt*S(angle),z+r*S(angle))
        g.rod('gold',p(a),p(b),thick)
        if i%8==0:
            px,py,pz=p(a)
            g.ring('window',px,py,[(thick*.8,pz-.15),(thick*1.4,pz),(thick*.8,pz+.18)],8)


def stage_geom(stage):
    g=Geometry()
    if stage==0:
        # Island groups have their own silhouettes and construction styles.
        land(g,-41,-9,23,23,3.5,11,'basalt',.34)
        land(g,42,-8,24,24,6.5,15,'sandstone',2.20)
        land(g,0,13,23,22,16,20,'white_marble',1.2)
        land(g,0,-37,15,14,-2.5,12,'moss_stone',2.6)
        # Land carving and gentle water basins for a rich stage-0 landscape.
        for x,y,h,r in [(-40,-7,4.2,8),(43,-7,7.2,8),(0,13,16.8,9)]:
            g.ring('patina_copper',x,y,[(r+1,h+.2),(r+.1,h+.35)],40)
            g.ring('water',x,y,[(r,h+.35),(r,h+.48)],40)
        for k in range(10):
            xx=-30+k*8;y=-45+7*C(k*.8)
            g.ring('moss_stone',xx,y,[(2,-2),(1.2,.3),(.15,2.8)],7,.8,.16*k)
    elif stage==1:
        # Three separate roads shaped around their distinct islands.
        for cx,cy,z in [(-41,-9,3.95),(42,-8,6.95),(0,13,16.55)]:
            for t in range(34):
                a=TAU*t/34
                x=cx+14*C(a);y=cy+13*S(a)
                g.box('sandstone',x,y,z,2.5,3,.22)
        steps(g,-40,-15,3.55,10)
        steps(g,42,-14,6.55,10)
    elif stage==2:
        for xx,yy,zz,h in [(50,8,6.8,18),(33,8,6.8,16),(12,16,16.4,26),(-10,21,16.4,25)]:
            waterfall(g,xx,yy,zz,3.4,h)
        for x,y,z in [(-43,-18,4),(0,13,16.9),(42,-8,6.9)]:
            g.ring('water',x,y,[(4.3,z),(4.0,z+.12)],24)
    elif stage==3:
        # Cliffside kingdom of turquoise domes.
        for j in range(10):
            a=j*TAU/10;r=12*(.65 if j%3==0 else 1)
            x=42+r*C(a);y=-8+r*S(a)
            dome(g,x,y,6.9,1.9+j%3*.35,2.1+j%4*.25)
        dome(g,42,-8,7.25,7,7)
        sky_bridge(g,26,-10,7,42,-8,7,2.6)
    elif stage==4:
        # Steam-powered manufactories with piston towers and turbine blades.
        for x,y in [(-53,-19),(-31,-20),(-49,4),(-30,2)]:
            machinery(g,x,y,4)
            g.ring('basalt',x,y,[(2.5,4),(2.1,7),(1.4,20),(1.2,22)],12)
            g.ring('gold',x,y,[(1.5,18),(1.55,18.4)],12)
            for side in (-1,1):
                g.rod('patina_copper',(x,y+side*2,7),(x+3,y+side*2,7.3),.38)
    elif stage==5:
        # High palace terrace with ascending levels.
        for j in range(5):
            w=30-j*3;h=1.2
            g.box('white_marble',0,13,16.7+j*1.9,w,w*.74,h)
            g.box('gold',0,13,17.78+j*1.9,w+.4,w*.74+.3,.18)
        for x in (-10.5,-5.25,0,5.25,10.5):
            for y in (5.4,20.6):
                g.ring('white_marble',x,y,[(.60,17),(0.48,24),(0.62,24.4)],12)
                g.ring('gold',x,y,[(.6,24.4),(.62,24.65)],12)
        dome(g,0,13,26.4,8.5,8.5,False)
        for k in range(8):
            a=k*TAU/8
            dome(g,13*C(a),13+11*S(a),24.1,2.1,3.3)
    elif stage==6:
        # Lamp-lit squares with hanging gardens and plazas.
        for j in range(24):
            a=j*TAU/24
            x=16*C(a);y=13+15*S(a)
            g.ring('gold',x,y,[(.40,16.6),(.22,19.4),(.24,19.75)],9)
            g.ring('window',x,y,[(.45,19.75),(.16,20.7),(.08,21)],10)
        for j in range(14):
            a=j*TAU/14;x=43+19*C(a);y=-8+19*S(a)
            g.ring('foliage',x,y,[(.85,6.9),(1.2,8.2),(.5,9.6)],9)
        for x,y in [(-8,10),(8,10),(-8,16),(8,16)]:
            dome(g,x,y,29,2.5,3.2)
    elif stage==7:
        # Three suspended sky bridges are the physical connection of the city.
        sky_bridge(g,-22,-7,4, -11,8,16.8,3)
        sky_bridge(g,23,-7,7, 10,5,16.8,3)
        sky_bridge(g,-9,-29,-2, -6,-7,16.8,3)
        # cables and hanging arches (visible underneath bridge slabs)
        for x0,y0,z0,x1,y1,z1 in [(-22,-7,4,-11,8,17),(23,-7,7,10,5,17)]:
            for i in range(17):
                t=i/16
                x=x0+(x1-x0)*t;y=y0+(y1-y0)*t
                g.rod('gold',(x,y,z0+(z1-z0)*t+1.3),(x,y,z0+(z1-z0)*t+3.5-1.4*S(t*math.pi)),.08)
    elif stage==8:
        # Harbor airship fleet, airborne rail platforms and spinning propellers.
        for x,y,z in [(-49,-32,3.9),(-20,-19,3.9),(41,-37,6.9)]:
            g.box('wood',x,y,z,6.5,3.5,.7)
            for dx in (-2.6,2.6):
                g.rod('gold',(x+dx,y,z+.7),(x+dx,y,z+3.2),.12)
        for x,y in [(-45,5),(-34,-6),(48,9)]:
            g.ring('patina_copper',x,y,[(.9,8),(1.2,10),(.9,13)],12)
            g.ring('gold',x,y,[(1.5,13),(1.5,13.3)],12)
    elif stage==9:
        # Golden circular sky-palace halo — major distinctive world signature.
        ring_vertical(g,0,13,39,17,.50,.12)
        ring_vertical(g,0,13,39,21,.19,.3)
        for a in range(8):
            theta=a*TAU/8
            x=23*C(theta);y=13+21*S(theta)
            soaring_tower(g,x,y,16.8,12,2.1)
    elif stage==10:
        # Extra elevated palaces and vaulted sky platforms, glowing dome skyline.
        for cx,cy,z in [(-1,40,19),(30,13,12),(-30,16,12)]:
            g.ring('white_marble',cx,cy,[(5,z-2),(7,z),(5,z+.7)],12)
            dome(g,cx,cy,z+.7,4.8,4.5,True)
            for j in range(6):
                t=j*TAU/6
                g.ring('gold',cx+6*C(t),cy+6*S(t),[(.4,z),(.42,z+2)],8)
        sky_bridge(g,-1,27,16.8,-1,35,19,3.0)
    elif stage==11:
        # Celestial horizon spires, glowing copper sentinels, hanging luminance.
        for j in range(12):
            a=j*TAU/12; x=29*C(a);y=13+28*S(a)
            soaring_tower(g,x,y,16.7,17+j%4*2.6,1.45)
            g.box('window',x,y,18,.4,.4,2.5)
        for x,y,z in [(-55,-9,6),(55,-9,8),(-2,13,35)]:
            g.ring('gold',x,y,[(2.2,z),(1.9,z+3),(.4,z+5)],16)
            g.ring('window',x,y,[(1.6,z+3.7),(1.8,z+4.3)],16)
    elif stage==12:
        # Grand final crown, taller gold observation dome, world completion.
        for j in range(18):
            t=j*TAU/18;x=28*C(t);y=13+26*S(t)
            g.ring('gold',x,y,[(1.2,17),(1,19),(1.2,22)],12)
            g.ring('window',x,y,[(.8,22),(1.1,23),(.07,26)],12)
        ring_vertical(g,0,13,48,27,.70,.2)
        ring_vertical(g,0,13,48,32,.32,-.15)
        dome(g,0,13,39,6.5,7.5,False)
        for x,y,z in [(-53,23,33),(51,22,31),(-7,-29,27)]:skyship(g,x,y,z,18)
    else:raise ValueError(stage)
    return g


def moving_water():
    g=Geometry()
    for xx,yy,zz,h in [(50,8,6.8,18),(33,8,6.8,16),(12,16,16.4,26),(-10,21,16.4,25)]:
        for k in range(6):
            g.rod('window',(xx-1.25+k*.5,yy+.19,zz-.75),
                  (xx-1.25+k*.5,yy+.2,zz-h+.6),.040)
    return g


def spinning_ring():
    g=Geometry();ring_vertical(g,0,13,39,16.2,.22,.1)
    return g

def drifting_lanterns():
    g=Geometry()
    for k in range(35):
        theta=k*2.399963; x=24*C(theta);y=13+22*S(theta)
        z=19+k%8*1.8
        g.ring('window',x,y,[(.15,z),(.30,z+.5),(.13,z+1.0)],8)
    return g

def atmospheric_clouds():
    g=Geometry()
    # This stage-zero animation ensures the city feels alive before purchases.
    for i in range(14):
        angle=i*TAU/14
        rr=48+8*S(i*2.2)
        x=rr*C(angle);y=10+rr*.8*S(angle);z=24+(i%4)*4
        for j in range(3):
            xx=x+j*.76-1;yy=y+j*.25
            g.ring('white_marble',xx,yy,[(1.1,z-.5),(2.1,z),(1.3,z+.8),(.03,z+1.0)],10,1.3,i*.1)
    return g

def bridge_flags():
    g=Geometry()
    for k in range(12):
        a=k*TAU/12;x=19*C(a);y=13+19*S(a)
        z=20.4
        g.rod('wood',(x,y,z),(x,y,z+2.9),.1)
        g.face('cherry',(x,y,z+2.7),(x+.65,y,z+2.4),(x,y,z+2.0))
    return g


def vapor():
    g=Geometry()
    for xx,yy in [(-53,-19),(-31,-20),(-49,4),(-30,2)]:
        for j in range(6):
            x=xx+S(j*1.7)*1.3;y=yy+C(j*.9)*1.2
            z=25+j*1.6
            g.ring('white_marble',x,y,[(.45,z),(.78,z+.3),(.22,z+.7)],8,.8,j*.15)
    return g


def decorations(m):
    for bit in range(8):
        g=Geometry();a=bit*TAU/8;x=15*C(a);y=13+15*S(a);z=16.9
        if bit%2==0:
            dome(g,x,y,z,1.75,1.75)
        else:
            g.ring('foliage',x,y,[(.7,z),(1.2,z+1.5),(.4,z+3.4)],10)
            g.ring('window',x,y,[(.18,z+3.4),(.36,z+3.7)],8)
        idx=m.add(g,4,'Aether optional decoration %02d'%bit,1/70)
        m.doc['nodes'][idx]['extras']['anchorDecorBit']=bit


def add_animation(m,idx,mode='bob',period=12):
    assert m.doc['animations']
    a=m.doc['animations'][0]
    times=[0,period*.25,period*.5,period*.75,period]
    if mode=='bob':
        values=[[0,0,0],[0,0,.055],[0,0,.08],[0,0,.04],[0,0,0]]
        path='translation';kind='VEC3'
    elif mode=='water':
        values=[[0,0,0],[0,0,-.065],[0,0,-.11],[0,0,-.045],[0,0,0]]
        path='translation';kind='VEC3'
    elif mode=='vapor':
        values=[[0,0,0],[0,0,.035],[0,0,.11],[0,0,.06],[0,0,0]]
        path='translation';kind='VEC3'
    elif mode=='cloud':
        values=[[0,0,0],[.06,0,.02],[.12,.02,0],[.07,.01,-.02],[0,0,0]]
        path='translation';kind='VEC3'
    elif mode=='turn':
        values=[]
        for i in range(5):
            ang=TAU*i/4
            values.append([0,0,S(ang*.5),C(ang*.5)])
        path='rotation';kind='VEC4'
    else:raise ValueError(mode)
    samplers=a['samplers'];channels=a['channels']
    index=len(samplers)
    samplers.append(dict(input=m.data([[t] for t in times],'SCALAR'),output=m.data(values,kind),interpolation='LINEAR'))
    channels.append(dict(sampler=index,target=dict(node=idx,path=path)))


def main():
    root=Path(__file__).resolve().parents[1]
    template=root/'app/src/main/assets/worlds/celestial/celestial_master.glb'
    output=root/'app/src/main/assets/worlds/aether/aether_master.glb'
    m=Master(template)
    m.root['children']=[]
    m.doc['animations']=[dict(name='Aether Crown ambient motion',samplers=[],channels=[])]
    m.doc.setdefault('extras',{}).update(anchorRealm='aether',anchorCampaignVersion=38,
        anchorArtDirection='Original skyborne clockwork empire plus golden halo palace plus cliffside aqueduct city')
    # Unique non-textured materials, compatible with both PBR and known-good v36 baked colors.
    color={
        'basalt':(.25,.29,.34),'white_marble':(.93,.86,.69),
        'slate_roof':(.28,.36,.44),'patina_copper':(.30,.64,.70),
        'wood':(.35,.23,.20),'moss_stone':(.32,.54,.45),
        'water':(.28,.70,.89),'window':(.97,.81,.43),
        'foliage':(.29,.56,.37),'sandstone':(.83,.72,.54),
        'gold':(.98,.77,.31),'amethyst':(.58,.45,.78),'cherry':(.92,.65,.82)
    }
    for mat in m.doc['materials']:
        name=mat['name'].split('_',1)[1]
        mat['name']='aether_'+name
        pbr=mat['pbrMetallicRoughness'];pbr.pop('baseColorTexture',None)
        pbr['baseColorFactor']=list(color[name])+[1.0]
        pbr['metallicFactor']=.22 if name in ('gold','patina_copper') else .025
        pbr['roughnessFactor']=.68
        mat.pop('normalTexture',None);mat.pop('occlusionTexture',None)
        mat['doubleSided']=True
    for st in range(13):
        idx=m.add(stage_geom(st),st,'Aether district %02d: structural expansion'%st,1/70)
    for st,geom,mode,period,name in [
        (0,atmospheric_clouds(),'cloud',18,'Sky cloud banks drifting'),
        (2,moving_water(),'water',6,'Waterfall streaming highlights'),
        (4,vapor(),'vapor',9,'Steam factory rising vapor'),
        (6,drifting_lanterns(),'bob',11,'Night market lantern drift'),
        (7,bridge_flags(),'bob',5,'Bridge fluttering pennants'),
        (8,stage_geom(8),'bob',10,'Airship fleet drifting'),
        (9,spinning_ring(),'turn',28,'Golden sky orrery slowly rotating'),
        (10,drifting_lanterns(),'bob',13,'Palace procession lanterns'),
        (11,spinning_ring(),'turn',43,'Observation orrery ring movement'),
        (12,spinning_ring(),'turn',34,'Final sky crown movement')]:
        # Stage 8's dynamic detail is an independent copy of the airship model;
        # the purchased structural stage remains stationary while its second part bobs.
        if st==8:
            geom=Geometry()
            for x,y,z,l in [(-49,-32,27,15),(-20,-19,35,19),(41,-37,30,16)]:skyship(geom,x,y,z,l)
        if st==12:
            geom=Geometry();ring_vertical(geom,0,13,48,31.5,.23,-.15)
        idx=m.add(geom,st,name,1/70);add_animation(m,idx,mode,period)
    decorations(m)
    m.save(output)
    bake(output)
    print('NEW WORLD GENERATED',output,output.stat().st_size)

if __name__=='__main__':main()
