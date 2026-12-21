"""Upgrade v33 masters in-place from backup input. python build_world_districts.py INPUT_WORLDS OUTPUT_WORLDS"""
import json
import math
import random
import struct
import sys
from collections import defaultdict
from pathlib import Path

import numpy as np

TAU = math.tau
sin, cos = math.sin, math.cos


class Geometry:
    """Unindexed triangles grouped by finish, with face normals and planar UVs."""
    def __init__(self):
        self.parts = defaultdict(list)

    def face(self, mat, *points):
        for i in range(1, len(points)-1):
            self.parts[mat].extend((points[0], points[i], points[i+1]))

    def ring(self, mat, x, y, profile, sides=32, stretch=1, phase=0):
        loops = [[(x+r*cos(phase+i*TAU/sides), y+r*stretch*sin(phase+i*TAU/sides), z)
                  for i in range(sides)] for r,z in profile]
        for a,b in zip(loops,loops[1:]):
            for i in range(sides):
                j=(i+1)%sides
                self.face(mat,a[i],a[j],b[j],b[i])
        self.face(mat,*loops[-1])

    def box(self,mat,x,y,z,w,d,h):
        a=[(x+u*w/2,y+v*d/2,z) for u,v in ((-1,-1),(1,-1),(1,1),(-1,1))]
        b=[(u,v,z+h) for u,v,_ in a]
        self.face(mat,*b)
        for i in range(4):
            j=(i+1)%4
            self.face(mat,a[i],a[j],b[j],b[i])

    def rod(self,mat,a,b,r,tip=None):
        a,b=np.array(a),np.array(b)
        axis=b-a
        axis=axis/np.linalg.norm(axis)
        u=np.cross(axis,(0,1,0) if abs(axis[1])<.9 else (1,0,0))
        u/=np.linalg.norm(u)
        v=np.cross(axis,u)
        vec=[cos(i*TAU/8)*u+sin(i*TAU/8)*v for i in range(8)]
        for i,n in enumerate(vec):
            m=vec[(i+1)%8]
            t=r if tip is None else tip
            self.face(mat,a+r*n,a+r*m,b+t*m,b+t*n)


def roof(g,x,y,z,r):
    # Four concave hip-roof faces with swept corners and individual raised ribs.
    for side in range(4):
        a=side*TAU/4
        def p(t,s):
            extent=r*(.14+.86*t)
            u,v=s*extent,extent
            return (x+u*cos(a)-v*sin(a),y+u*sin(a)+v*cos(a),
                    z+r*(.46*(1-t)**1.8+.13*t*t*abs(s)**3))
        for k in range(14):
            s0,s1=k/7-1,(k+1)/7-1
            for l in range(5):
                t0,t1=l/5,(l+1)/5
                g.face('slate_roof',p(t0,s0),p(t0,s1),p(t1,s1),p(t1,s0))
                if k%2==0:g.rod('patina_copper',p(t0,s0),p(t1,s0),r*.009)
            g.rod('wood',p(1,s0),p(1,s1),r*.038)


def pagoda(g,x,y,base,r,levels):
    z=base
    for i in range(levels):
        size=r*(1-.11*i)
        h=size*.70
        g.box('wood',x,y,z,size*1.62,size*1.62,.32)
        g.box('white_marble',x,y,z+.32,size*1.13,size*1.13,h)
        for dx in (-.63,0,.63):
            for dy in (-.63,0,.63):
                if dx or dy:g.rod('wood',(x+dx*size,y+dy*size,z),(x+dx*size,y+dy*size,z+h+.5),size*.048)
        roof(g,x,y,z+h+.38,size)
        z+=h+.38+size*.39
    g.rod('gold',(x,y,z),(x,y,z+2.2),.14,.035)
    for i in range(5):g.ring('gold',x,y,[(.36-i*.046,z+i*.28),(.28-i*.04,z+i*.28+.13)],12)


def tree(g,x,y,z,s,rng):
    g.rod('wood',(x,y,z),(x+.24*s,y,z+3*s),.36*s,.19*s)
    for i in range(9):
        a=i*2.4
        dx,dy=s*(1.2+rng.random())*cos(a),s*(1.2+rng.random())*sin(a)
        h=z+s*(3.5+rng.random()*1.9)
        g.rod('wood',(x+.24*s,y,z+2.2*s),(x+dx,y+dy,h),.18*s,.045*s)
        g.ring('cherry',x+dx,y+dy,[(.3*s,h-.8*s),(1.4*s,h-.35*s),(1.6*s,h+.3*s),(.85*s,h+.85*s),(.15*s,h+s)],9,.8,rng.random())


def gate(g,x,y,z,s):
    for side in (-1,1):
        xx=x+side*2.2*s
        g.rod('patina_copper',(xx,y,z),(xx-side*.18*s,y,z+5*s),.29*s,.23*s)
        g.ring('basalt',xx,y,[(.44*s,z),(.38*s,z+.6*s)])
    g.box('patina_copper',x,y,z+3.5*s,5.8*s,.35*s,.34*s)
    for i in range(12):
        u,v=(i-6)/6,(i-5)/6
        g.rod('wood',(x+u*3.4*s,y,z+(4.9+.35*u*u)*s),(x+v*3.4*s,y,z+(4.9+.35*v*v)*s),.25*s)


def bridge(g,x,y,length,z):
    def h(t):return z+1.65*(1-t*t)
    for i in range(28):
        t=(i-13.5)/14
        g.box('wood',x+t*length/2,y,h(t),length/28+.03,2.2,.24)
    for side in (-1,1):
        yy=y+side*1.03
        for i in range(8):
            a,b=i/4-1,(i+1)/4-1
            g.rod('patina_copper',(x+a*length/2,yy,h(a)),(x+a*length/2,yy,h(a)+1.35),.11)
            g.rod('patina_copper',(x+a*length/2,yy,h(a)+1.3),(x+b*length/2,yy,h(b)+1.3),.10)


def bank(y):return -4+2.5*sin(y*.17)
def ground(x,y):
    stream=abs(x-bank(y))
    ridge=7*math.exp(-((x+15)/6)**2-((y-11)/6)**2)
    return -.95+min(1,stream/4)**2*1.8+ridge+.19*sin(x*.45)*cos(y*.4)


def sakura(g,stage):
    rng=random.Random(321+stage)
    if stage==0:
        # Elliptical stepped rock shelf, with the stream physically cut into its surface.
        n=80; rows=27
        def p(j,i):
            a=TAU*i/n;r=j/rows
            x=22*r*cos(a)*(1+.055*sin(3*a));y=18*r*sin(a)
            return (x,y,ground(x,y))
        for j in range(rows):
            for i in range(n):
                g.face('moss_stone',p(j,i),p(j+1,i),p(j+1,i+1),p(j,i+1))
        for i in range(n):
            a,b=p(rows,i),p(rows,i+1)
            def foot(v):return (v[0]*.90,v[1]*.90,-3+.55*sin(v[0]))
            g.face('basalt',a,foot(a),foot(b),b)
        for x,y in [(-13,9),(-16,7),(-12,12),(14,6),(13,-6)]:
            tree(g,x,y,ground(x,y),.9,rng)
        gate(g,5,-11,ground(5,-11),1)
        pagoda(g,-14,11,ground(-14,11),2,1)
        for i in range(60):
            y=-17+i*.55;t=y+.55
            g.face('water',(bank(y)-2.25,y,-.25),(bank(y)+2.25,y,-.25),(bank(t)+2.25,t,-.25),(bank(t)-2.25,t,-.25))
    elif stage==1:
        for i in range(24):
            y=-13+i*.85;x=6+.7*sin(y*.28)
            g.box('sandstone',x,y,ground(x,y),2,.74,.15)
    elif stage==2:
        for i in range(11):
            x=-14+i*.35
            g.face('water',(x,8,ground(x,8)+.15),(x+.36,8,ground(x+.36,8)+.15),(x+.36,3,-.18),(x,3,-.18))
        bridge(g,bank(-8),-8,9,.45)
    elif stage==3:
        for x,y in [(-15,-6),(-13,-4),(-10,1),(12,-9),(11,8),(4,12)]:
            tree(g,x,y,ground(x,y),1,rng)
    elif stage in (4,8):
        for x,y in ([(13,-4),(14,2)] if stage==4 else [(-13,-2),(-12,3)]):
            pagoda(g,x,y,ground(x,y),2.5,2)
    elif stage==5:
        g.box('basalt',5,4,.65,9,9,.65)
        pagoda(g,5,4,1.30,4.4,3)
    elif stage==6:
        for i in range(10):
            y=-12+2.1*i;x=8.2
            g.ring('basalt',x,y,[(.45,.8),(.26,1.15),(.18,1.95),(.5,2.04)],8)
            g.box('window',x,y,2.04,.58,.58,.56)
            roof(g,x,y,2.62,.52)
    elif stage==7:bridge(g,bank(6),6,11,.62)
    elif stage==9:
        for i in range(7):gate(g,4+.3*i,9+.88*i,ground(4+.3*i,9+.88*i),.72)
    elif stage==10:pagoda(g,-10,-8,ground(-10,-8),3.1,3)
    elif stage==11:
        for i in range(6):
            x=9+i*1.35;y=6
            g.box('white_marble',x,y,.8,1.4,.48,1.85)
            roof(g,x,y,2.7,.93)
    elif stage==12:
        pagoda(g,1,12,ground(1,12),4.0,5)


def landmark(g,key,stage):
    # Four successive additions to one architectural precinct.
    k=(5,10,11,12).index(stage)
    z0=1
    if key=='sol':
        for j in range(3*k,3*k+3):
            r=15-j*.94
            g.box('sandstone',0,4,z0+j*1.45,r*2,r*2,1.45)
            for i in range(4):
                g.box('white_marble',0,4-r-1+i*.24,z0+j*1.45+i*.34,4,1.8,.39)
        if k==3:g.box('gold',0,4,18.4,5,5,3)
    elif key=='emerald':
        # Broken horseshoe terraces with an open ravine through the ruin.
        for j in range(2*k,2*k+2):
            r=17-j*1.45
            for i in range(15):
                a=(i+2)*TAU/18
                g.box('moss_stone',r*cos(a),4+.75*r*sin(a),0,4.9,4,3+j*2.3)
                g.box('sandstone',r*cos(a),4+.75*r*sin(a),3+j*2.3,5.3,4.4,.65)
    elif key=='chola':
        for j in range(k*2,k*2+2):
            w=19-j*1.84;z=1+j*2.6
            g.box('sandstone',0,4,z,w,w*.57,2.5)
            g.box('gold',0,4,z+2.25,w+.7,w*.57+.6,.42)
            for i in range(7):
                x=w*(i-3)/7
                g.ring('white_marble',x,4-w*.30,[(.3,z+.22),(.49,z+1),(.27,z+1.73),(.06,z+2.15)],8)
        if k==3:
            for i in range(5):g.ring('gold',i-2,4,[(.28,21.8),(.44,22.4),(.03,23.2)],10)
    elif key=='jade':
        x,y=[(-11,4),(10,7),(-4,16),(4,-8)][k]
        h=13+k*3
        g.ring('moss_stone',x,y,[(6,.2),(4.8,h*.38),(3.5,h*.77),(2.8,h)],9,.81,k)
        pagoda(g,x,y,h,2.7,2)
        if k:g.rod('wood',(x,y,h),(-11,4,13),.53)
    elif key=='lotus':
        for i in range(13):
            a=(i+k*.5)*TAU/13
            def petal(t,s):
                r=1.2+(10-k*1.43)*sin(t*1.4)
                width=2.1*(sin(math.pi*t)**.8)*s
                return (r*cos(a)-width*sin(a),4+r*sin(a)+width*cos(a),
                        1+k*1.5+(6+k)*t*t+.5*s*s*sin(math.pi*t))
            for j in range(8):
                for u,v in [(-1,0),(0,1)]:
                    g.face('cherry' if k%2==0 else 'white_marble',petal(j/8,u),petal((j+1)/8,u),petal((j+1)/8,v),petal(j/8,v))
    elif key=='moonlit':
        r=5+k*3.2
        for i in range(56):
            if (i+k*11)%28<3:continue
            a,b=i*TAU/56,(i+1)*TAU/56
            g.rod('foliage',(r*cos(a),4+r*sin(a),1.3),(r*cos(b),4+r*sin(b),1.3),1.15)
        if k==0:g.ring('water',0,4,[(3,.55),(3,.6)])
    elif key=='arcane':
        x,y=[(0,4),(-8,7),(8,7),(0,-5)][k]
        h=15-k*1.6
        g.ring('sandstone',x,y,[(4,.4),(3.3,2),(2.6,h-2),(3.8,h),(3,h+1)],12)
        g.ring('patina_copper',x,y,[(3.2*cos(i*1.55/10),h+1+3.2*sin(i*1.55/10)) for i in range(11)])
        for j in range(24):
            a,b=j*TAU/24,(j+1)*TAU/24
            def orbit(t):return(x+4.4*cos(t),y+1.2*sin(t),h+3+4.3*sin(t))
            g.rod('gold',orbit(a),orbit(b),.15)
    elif key=='celestial':
        x,y=[(-9,1),(8,5),(0,15),(0,-8)][k];z=9+2*k
        g.ring('basalt',x,y,[(.2,z-6),(4,z-2),(5,z)],9)
        g.ring('white_marble',x,y,[(4.8,z),(4.8,z+.8),(2.9,z+1),(2.9,z+8)],12)
        g.ring('slate_roof',x,y,[(3.6,z+8),(.12,z+15)],8)
        if k:g.rod('gold',(-9,1,9),(x,y,z),.72)
    elif key=='skyglass':
        x,y=[(-6,2),(5,6),(1,-5),(-3,12)][k]
        h=17+4*k
        for j in range(9):
            z=h*j/9;r=4.2-j*.23
            g.ring('patina_copper',x+j*.16,y,[(r,z),(r-.12,z+h/9)],6,.7,j*.055)
            g.ring('window',x+j*.16,y,[(r+.05,z+.3),(r+.05,z+.5)],6,.7,j*.055)
        if k:g.rod('window',(x,y,h*.5),(-6,2,9),.46)
    elif key=='bazaar':
        for i in range(3):
            x=(k-1.5)*7;y=(i-1)*8+4;h=4.6+(i+k)%3
            g.ring('sandstone',x,y,[(3,0),(3,h)],8)
            g.ring('patina_copper',x,y,[(3*cos(j*1.55/8),h+3*sin(j*1.55/8)) for j in range(9)],24)
            for m in range(7):
                u=x-2.8+m*.8
                g.face('cherry' if m%2 else 'gold',(u,y-2.8,3.8),(u+.8,y-2.8,3.8),(u+.8,y-5,2.8),(u,y-5,2.8))
    else:  # Infinity: concentric curtain walls punctuated by a rising spire.
        h=6+k*4;r=16-k*3.4
        for i in range(6):
            a,b=i*TAU/6,(i+1)*TAU/6
            x,y=r*cos(a),4+r*sin(a)
            g.ring('white_marble',x,y,[(2.2,.2),(1.65,h),(2.2,h+.7)],10)
            g.ring('slate_roof',x,y,[(2.4,h+.7),(.12,h+6+k*1.9)],8)
            g.rod('sandstone',(x,y,h*.44),(r*cos(b),4+r*sin(b),h*.44),.78)
        if k==3:g.ring('gold',0,4,[(2.8,1),(2.4,19),(1.8,24),(.1,36)],8)


def landscape(g,key):
    """Build the occupied districts on a level shelf. Sculpt the outer landscape independently."""
    styles={
        'sol':(65,48,4,2,'sandstone'), 'jade':(56,55,3,4,'moss_stone'),
        'chola':(62,47,8,1,'sandstone'), 'emerald':(57,55,5,4,'moss_stone'),
        'lotus':(53,47,8,3,'white_marble'), 'arcane':(55,53,3,2,'moss_stone'),
        'moonlit':(54,51,6,2,'foliage'), 'celestial':(50,48,3,4,'white_marble'),
        'skyglass':(59,48,4,2,'basalt'), 'bazaar':(62,46,5,3,'sandstone'),
        'infinity':(58,54,7,4,'basalt')}
    rx,ry,lobes,ripple,mat=styles[key]
    square=key in ('sol','chola','skyglass','bazaar')
    def point(j,i):
        t=j/22;a=TAU*i/96
        r=1+ripple*.027*sin(lobes*a+.7)
        if square:r/=max(abs(cos(a)),abs(sin(a)))**.73
        x,y=rx*r*t*cos(a),ry*r*t*sin(a)
        outer=max(0,(t-.70)/.30)
        h=-.14+.15*sin(x*.28)*cos(y*.17)
        if key=='sol':h+=outer*(2+3*max(0,sin(3*a+.9)))
        if key=='jade':h+=outer**1.1*(3+15*(.5+.5*sin(7*a))**2)
        if key=='emerald':h+=math.floor(outer*4)*1.3
        if key=='lotus':h-=outer*1.4
        if key=='arcane':h+=outer*4*(1+sin(3*a))
        if key=='infinity':h+=outer*7*(1+cos(5*a))
        if key in ('chola','bazaar','moonlit','lotus'):
            # A recessed rectangular tank, branching canals, or a palace moat.
            if key=='chola' and abs(x-15)<6 and abs(y+9)<8:h=-1
            if key=='bazaar' and (abs(x+9)<2 or abs(y-16)<2):h=-1
            if key=='lotus' and 15<math.hypot(x,y)<23:h=-1
            if key=='moonlit' and 17<math.hypot(x,y-4)<20:h=-1
        return x,y,h
    for j in range(22):
        for i in range(96):
            a,b,c,d=point(j,i),point(j+1,i),point(j+1,i+1),point(j,i+1)
            g.face(mat,a,b,c,d)
            if min(a[2],b[2],c[2],d[2])<-.65:
                g.face('water',*((x,y,-.35) for x,y,z in (a,b,c,d)))
    for i in range(96):
        a,b=point(22,i),point(22,i+1)
        def ledge(p,s,h):return p[0]*s,p[1]*s,h
        depth=12 if key in ('celestial','infinity') else 5
        g.face('basalt',a,ledge(a,.91,-depth),ledge(b,.91,-depth),b)
    if key=='jade':
        for i in range(8):
            x,y=-42+i*11,34+5*sin(i);h=14+7*cos(i*2.2)
            g.ring('moss_stone',x,y,[(5,0),(4.4,h*.4),(2.8,h*.86),(.65,h)],10,.8,i)
    if key in ('jade','emerald','celestial'):
        for i in range(4):
            x=-23+i*.65; y=43 if key!='celestial' else 46
            for j in range(8):
                def fall(t):return (x,y+2*t,1-7*t*t)
                a,b=fall(j/8),fall((j+1)/8)
                g.face('water',a,(a[0]+.72,a[1],a[2]),(b[0]+.72,b[1],b[2]),b)
    if key=='skyglass':
        for x in range(-32,33,8):
            g.box('window',x,0,.18,.16,69,.05)
            g.box('white_marble',0,x,.19,69,.24,.05)
    if key=='celestial':
        for i in range(6):
            a=i*TAU/6
            x,y=58*cos(a),52*sin(a)
            g.ring('basalt',x,y,[(.2,-12),(4,-4),(6,.5)],9)
            g.rod('white_marble',(x*.73,y*.73,0),(x,y,.5),.54)


def quarter(g,key,stage):
    # Streets align with each city's mountain, tank, canal or curtain wall.
    k={0:0,4:1,8:2,9:3}[stage]
    n=2 if k==0 else 4
    for i in range(n):
        a=(i/n+k*.28)*TAU
        r=22+3*k
        x,y=r*cos(a),.78*r*sin(a)
        if key in ('bazaar','skyglass','chola','sol'):x,y=(-31,17,-18,30)[k]+.5*i,-18+10*i+k
        if key=='sol':
            for j in range(3):
                g.box('sandstone',x,y,.1+j*.85,7.6-j,5.1-j,.85)
            for dx in (-1.4,1.4):g.box('basalt',x+dx,y,2.65,.75,1.6,2)
            g.box('sandstone',x,y,4.65,4.7,2.2,.65)
        elif key=='chola':
            for dx in (-1.8,0,1.8):
                for dy in (-1.3,1.3):g.ring('sandstone',x+dx,y+dy,[(.42,0),(.34,.6),(.24,2.7),(.46,3.1)],8)
            g.box('gold',x,y,3.15,5.6,4,.48)
            for j in range(3):g.box('sandstone',x,y,3.6+j*.5,4.8-j,3.4-j*.73,.5)
        elif key=='jade':
            g.ring('moss_stone',x,y,[(3.9,-.1),(3.1,3), (2.3,4+k)],9)
            pagoda(g,x,y,4+k,2.8,1)
        elif key=='emerald':
            for dx in (-2,2):
                for j in range(4+i%2):g.box('moss_stone',x+dx+.12*sin(j),y,.85*j,1.4,2,.82)
            if i%2==0:g.box('sandstone',x,y,3.4,5.6,2.4,.9)
            g.rod('foliage',(x-2,y-1,3.7),(x-1,y-1.2,.7),.17)
        elif key=='lotus':
            g.ring('white_marble',x,y,[(3.5,0),(3.5,.65),(2.4,.8),(2.4,2.8)],16)
            for j in range(6):
                t=j*TAU/6
                g.ring('cherry',x+1.65*cos(t),y+1.65*sin(t),[(.75,2.3),(1,3.4),(.15,4.4)],8)
        elif key=='arcane':
            g.box('wood',x,y,.2,5.8,3.6,3.8)
            for j in range(4):g.box('window',x-2+j*1.3,y-1.86,1,.55,.12,1.9)
            g.ring('slate_roof',x,y,[(3.7,4),(1.1,6.5)],4,.78,.78)
            g.ring('gold',x+2.1,y,[(.42,3.9),(.25,6.5),(.06,7.5)],8)
        elif key=='moonlit':
            for j in range(7):
                g.box('foliage',x-3+j,y,.15,.96,.84,1.45)
                if j<4:g.box('foliage',x+3,y+j,.15,.8,.99,1.45)
            g.ring('white_marble',x-3,y,[(.5,0),(.39,2.45),(.55,2.65)],8)
            g.ring('window',x-3,y,[(.36,2.65),(.45,2.95),(.05,3.35)],8)
        elif key=='celestial':
            g.ring('basalt',x,y,[(.1,-1),(2.5,2),(3.1,4)],9)
            g.ring('white_marble',x,y,[(2.6,4),(1.9,4.5),(1.9,8.1),(2.25,8.5)],10)
            g.ring('slate_roof',x,y,[(2.6,8.5),(.05,13)],8)
        elif key=='skyglass':
            h=5.3+(i%3)*2.3+k
            g.ring('patina_copper',x,y,[(2.1,0),(2.1,h*.65),(1.2,h),(.2,h+1.7)],5,.7,.3*i)
            for j in range(3):g.ring('window',x,y,[(2.15,h*.15*(1+j)),(2.15,h*.15*(1+j)+.15)],5,.7,.3*i)
        elif key=='bazaar':
            for dx in (-2,2):
                for dy in (-1.5,1.5):g.rod('wood',(x+dx,y+dy,0),(x+dx,y+dy,3.2),.11)
            for j in range(6):
                u=x-2.4+j*.8
                for v in (-1,1):
                    g.face('cherry' if j%2 else 'gold',(u,y,4.4),(u+.8,y,4.4),(u+.8,y+v*2.3,2.9),(u,y+v*2.3,2.9))
            g.box('wood',x,y,.4,3.9,2.1,.59)
        else:
            for dx in (-2,2):
                g.ring('basalt',x+dx,y,[(1.5,0),(1.1,5.8),(1.4,6.3)],8)
                g.ring('slate_roof',x+dx,y,[(1.55,6.3),(.06,10+i)],6)
            g.box('white_marble',x,y,3.8,4,1.8,1.6)


def regional_motion(master,key):
    """One transform channel drives a small grouped effect, independent of the ledger."""
    g=Geometry();rng=random.Random(390)
    stage=0
    if key=='sol':
        stage=5
        for x in (-11,11):
            g.face('patina_copper',(x,4,6),(x+2.6,4,5.65),(x+1,3.8,4.1),(x,4,4.2))
        name='Temple pennants';delta=(0,.014,.003)
    elif key=='chola':
        stage=6
        for i in range(12):
            x=(-1 if i%2 else 1)*4;y=-14+2*i
            g.ring('gold',x,y,[(.35,.05),(.18,1.2),(.54,1.45)],12)
            g.ring('window',x,y,[(.15,1.45),(.22,1.6),(.04,2.25)],10)
        name='Processional bronze lamps';delta=(0,0,.0018)
    elif key=='emerald':
        for i in range(40):
            x,y,z=rng.uniform(-26,-6),rng.uniform(-15,18),rng.uniform(2,5)
            g.ring('window',x,y,[(.06,z),(.15,z+.12),(.02,z+.24)],6)
        name='Fireflies along the terraces';delta=(.012,.009,.014)
    else:
        master.materials['cloud']=len(master.doc['materials'])
        master.doc['materials'].append(dict(name='Jade mountain mist',alphaMode='BLEND',doubleSided=True,
            pbrMetallicRoughness=dict(baseColorFactor=[.83,.91,.89,.28],metallicFactor=0,roughnessFactor=1)))
        for i in range(18):
            y=14+i*.8;x=-20+2*sin(i*.3)
            g.ring('cloud',x,y,[(.8,4),(.95,4.16),(.4,4.28)],12,.36)
        name='Low clouds below the peaks';delta=(.025,.004,.002)
    idx=master.add(g,stage,name,1/70)
    times=master.data([[0],[2],[4],[6],[8]],'SCALAR')
    values=master.data([np.array(delta)*v for v in (0,.65,1,.35,0)],'VEC3')
    animation=master.doc['animations'][0]
    sampler=len(animation['samplers'])
    animation['samplers'].append(dict(input=times,output=values,interpolation='LINEAR'))
    animation['channels'].append(dict(sampler=sampler,target=dict(node=idx,path='translation')))


class Master:
    def __init__(self,path):
        source=path.read_bytes()
        size=struct.unpack_from('<I',source,12)[0]
        self.doc=json.loads(source[20:20+size])
        self.blob=bytearray(source[28+size:])
        self.materials={m['name'].split('_',1)[1]:i for i,m in enumerate(self.doc['materials']) if '_' in m.get('name','')}
        self.nodes=self.doc['nodes']
        self.root=self.nodes[self.doc['scenes'][0]['nodes'][0]]
        if self.root['name']!='world':raise ValueError('Expected original v33 world')

    def data(self,array,kind):
        arr=np.ascontiguousarray(array,dtype='<f4')
        doc=self.doc
        view=len(doc['bufferViews'])
        doc['bufferViews'].append(dict(buffer=0,byteOffset=len(self.blob),byteLength=arr.nbytes))
        self.blob.extend(arr.tobytes())
        doc['accessors'].append(dict(bufferView=view,componentType=5126,count=len(arr),type=kind,
                                     min=arr.min(axis=0).tolist(),max=arr.max(axis=0).tolist()))
        return len(doc['accessors'])-1

    def read(self,index,width):
        ac=self.doc['accessors'][index];v=self.doc['bufferViews'][ac['bufferView']]
        return np.frombuffer(self.blob,dtype={5126:'<f4',5125:'<u4',5123:'<u2',5121:'u1'}[ac['componentType']],
                             offset=v.get('byteOffset',0)+ac.get('byteOffset',0),count=ac['count']*width).reshape(-1,width).copy()

    def normals(self):
        cache={}
        for mesh in self.doc['meshes']:
            for p in mesh['primitives']:
                a=p['attributes']
                if 'NORMAL' in a:continue
                key=(a['POSITION'],p['indices'])
                if key not in cache:
                    pts=self.read(key[0],3);tri=self.read(key[1],1).reshape(-1,3)
                    cross=np.cross(pts[tri[:,1]]-pts[tri[:,0]],pts[tri[:,2]]-pts[tri[:,0]])
                    n=np.zeros_like(pts)
                    for col in tri.T:np.add.at(n,col,cross)
                    lengths=np.linalg.norm(n,axis=1);n[lengths<1e-10]=(0,0,1)
                    cache[key]=self.data(n/np.linalg.norm(n,axis=1)[:,None],'VEC3')
                a['NORMAL']=cache[key]

    def add(self,g,stage,name,scale):
        prim=[]
        for mat,coords in g.parts.items():
            faces=np.asarray(coords,dtype=float).reshape(-1,3,3)
            n=np.cross(faces[:,1]-faces[:,0],faces[:,2]-faces[:,0])
            keep=np.linalg.norm(n,axis=1)>1e-8
            faces,n=faces[keep],n[keep]
            if not len(n):continue
            n/=np.linalg.norm(n,axis=1)[:,None]
            # Project UVs along each face's dominant normal axis.
            axis=np.argmax(abs(n),axis=1)
            uv=np.zeros((len(n),3,2))
            for k,pair in enumerate(((1,2),(0,2),(0,1))):uv[axis==k]=faces[axis==k][:,:,pair]*.23
            vertices=np.column_stack((faces.reshape(-1,3),n.repeat(3,axis=0),uv.reshape(-1,2))).astype('<f4')
            vertices,indices=np.unique(vertices,axis=0,return_inverse=True)
            a={'POSITION':self.data(vertices[:,:3],'VEC3'),'NORMAL':self.data(vertices[:,3:6],'VEC3'),
               'TEXCOORD_0':self.data(vertices[:,6:],'VEC2')}
            indices=indices.astype('<u2' if len(vertices)<65536 else '<u4').ravel()
            view=len(self.doc['bufferViews']);off=len(self.blob)
            self.blob.extend(indices.tobytes());self.blob.extend(bytes(-len(self.blob)%4))
            self.doc['bufferViews'].append(dict(buffer=0,byteOffset=off,byteLength=indices.nbytes,target=34963))
            index=len(self.doc['accessors'])
            self.doc['accessors'].append(dict(bufferView=view,componentType=5123 if indices.itemsize==2 else 5125,
                                              count=len(indices),type='SCALAR'))
            prim.append(dict(attributes=a,indices=index,material=self.materials[mat],mode=4))
        idx=len(self.nodes)
        self.root['children'].append(idx)
        self.nodes.append(dict(name=name,mesh=len(self.doc['meshes']),scale=[scale]*3,extras={'anchorStage':stage}))
        self.doc['meshes'].append(dict(name=name,primitives=prim))
        return idx

    def compact(self):
        """Drop detached v33 meshes and repack referenced binary ranges once."""
        d=self.doc
        def retain(key, ids):
            ids=sorted(set(ids))
            d[key]=[d[key][i] for i in ids]
            return {old:new for new,old in enumerate(ids)}
        alive=set()
        def visit(i):
            if i not in alive:
                alive.add(i)
                for c in self.nodes[i].get('children',[]):visit(c)
        for scene in d['scenes']:
            for i in scene['nodes']:visit(i)
        ids=retain('nodes',alive)
        for scene in d['scenes']:scene['nodes']=[ids[i] for i in scene['nodes']]
        for n in d['nodes']:
            if 'children' in n:n['children']=[ids[i] for i in n['children']]
        for anim in d.get('animations',[]):
            anim['channels']=[c for c in anim['channels'] if c['target']['node'] in ids]
            for c in anim['channels']:c['target']['node']=ids[c['target']['node']]
            active=sorted({c['sampler'] for c in anim['channels']})
            anim['samplers']=[anim['samplers'][i] for i in active]
            for c in anim['channels']:c['sampler']=active.index(c['sampler'])
        if 'animations' in d:
            d['animations']=[anim for anim in d['animations'] if anim['channels']]
            if not d['animations']:del d['animations']
        meshes=retain('meshes',(n['mesh'] for n in d['nodes'] if 'mesh' in n))
        for n in d['nodes']:
            if 'mesh' in n:n['mesh']=meshes[n['mesh']]
        refs=[]
        for m in d['meshes']:
            for prim in m['primitives']:
                refs.extend((prim['attributes'],k) for k in prim['attributes'])
                if 'indices' in prim:refs.append((prim,'indices'))
        for anim in d.get('animations',[]):
            for sm in anim['samplers']:refs.extend([(sm,'input'),(sm,'output')])
        acc=retain('accessors',(o[k] for o,k in refs))
        for o,k in refs:o[k]=acc[o[k]]
        refs=d['accessors']+d['images']
        views=retain('bufferViews',(o['bufferView'] for o in refs))
        for o in refs:o['bufferView']=views[o['bufferView']]
        blob=bytearray()
        for v in d['bufferViews']:
            blob.extend(bytes(-len(blob)%4))
            off=v.get('byteOffset',0);v['byteOffset']=len(blob)
            blob.extend(self.blob[off:off+v['byteLength']])
        blob.extend(bytes(-len(blob)%4))
        self.blob=blob

    def save(self,path):
        self.compact()
        self.doc['buffers'][0]['byteLength']=len(self.blob)
        js=json.dumps(self.doc,separators=(',',':')).encode()
        js+=b' '*(-len(js)%4)
        path.parent.mkdir(parents=True,exist_ok=True)
        path.write_bytes(struct.pack('<4sIIII',b'glTF',2,28+len(js)+len(self.blob),len(js),0x4e4f534a)+js+
                         struct.pack('<II',len(self.blob),0x004e4942)+self.blob)


def build(path,out):
    key=path.parent.name;m=Master(path)
    # Remove old translated authoring origin, rotate both static and animated children to Y-up.
    # The old nodes already have a -4.1142857 Z translation. New nodes use the local origin.
    original=m.root['children'][:]
    chosen=[]
    for i in original:
        node=m.nodes[i];name=node['name'];extra=node.get('extras',{})
        if key=='sakura':
            if 'anchorDecorBit' not in extra:continue
            # Scale the inherited paid decorations to the new garden footprint.
            t=node['matrix'];t[0]=t[5]=t[10]=.024
        elif extra.get('anchorStage')==0 and name.startswith('STAGE_'):continue
        elif name.startswith('WATER_FLOW_'):continue
        elif extra.get('anchorStage') in (4,5,8,9,10,11,12) and name.startswith('STAGE_'):continue
        chosen.append(i)
    group=len(m.nodes)
    m.nodes.append(dict(name='Original districts',translation=[0,0,4+8/70],children=chosen))
    m.root['children']=[group]
    m.root['rotation']=[-math.sqrt(.5),0,0,math.sqrt(.5)]
    for material in m.doc['materials']:
        if 'normalTexture' in material:material['normalTexture']['scale']=.32
    m.normals()
    if key=='sakura':
        m.doc.pop('animations',None)
        for stage in range(13):
            g=Geometry();sakura(g,stage);m.add(g,stage,'Sanctuary district %02d'%stage,.05)
        g=Geometry()
        rng=random.Random(42)
        for i in range(55):
            x,y,z=rng.uniform(-14,-8),rng.uniform(-8,8),rng.uniform(2,6)
            g.face('cherry',(x-.09,y,z),(x,y-.12,z+.06),(x+.12,y,z),(x,y+.08,z-.05))
        idx=m.add(g,3,'Petals from the western grove',.05)
        t=m.data([[0],[2],[4],[6],[8]],'SCALAR')
        v=m.data([[0,0,0],[.03,.015,-.02],[.06,.02,-.032],[.026,.013,-.014],[0,0,0]],'VEC3')
        m.doc['animations']=[dict(name='Spring breeze',channels=[dict(sampler=0,target=dict(node=idx,path='translation'))],samplers=[dict(input=t,output=v,interpolation='LINEAR')])]
    else:
        g=Geometry();landscape(g,key);m.add(g,0,key+' landscape',1/70)
        for stage in (0,4,8,9):
            g=Geometry();quarter(g,key,stage);m.add(g,stage,f'{key} quarter {stage}',1/70)
        for stage in (5,10,11,12):
            g=Geometry();landmark(g,key,stage);m.add(g,stage,f'{key} landmark {stage}',1/56)
    if key in ('sol','chola','emerald','jade'):regional_motion(m,key)
    m.save(out/key/path.name)


if __name__=='__main__':
    for path in sorted(Path(sys.argv[1]).glob('*/*_master.glb')):
        build(path,Path(sys.argv[2]))
