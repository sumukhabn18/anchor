"""Individually authored staged GLB worlds. Original geometry; concept art is reference only."""
from pathlib import Path
import math, random, sys
import numpy as np
from build_world_districts import Master, Geometry, pagoda, roof
from bake_realm_colors_v36 import bake, linear
from build_aether_crown_v38 import skyship, ring_vertical, sky_bridge
T=math.tau; S=math.sin; C=math.cos
KEYS='sol jade chola emerald lotus arcane moonlit celestial skyglass bazaar infinity aether'.split()
PALETTES=['bb864e e6bd7d 9b5733 72432d c28c43 6d8e55 ffda85','647c67 e1d7b0 234d4a 76463b c3a16a 48794a ffe3a0','9c8260 c9a77b 825335 674737 d7a24c 5b8052 ffcb70','586c40 b4aa79 777b50 66543c ba9556 437846 f9c777','77a894 f2dfc4 ba729b 74527b e8b96a 459469 ffe2a0','72758c d8cfba 36546b 54435b d4ac66 5a816b adbbff','5e748a aabed1 344971 3f4160 d8b477 527878 ffda9a','8199b0 e7e6d5 5782a5 5b698c e3bb7b 75a3a5 c9f1ff','546a83 b0d1d9 2682aa 374b70 8de5d8 5d9d86 98f7f6','a78168 e9c9a2 995d9b 594a7d edbf69 648d66 ffdb8d','5a536e b9a8c8 4d355e 38354d dcab70 725987 dc8dff','8b8475 eadcc0 4a818b 75503b f1c46c 77936b ffdd98']
def rgb(h):return linear(np.array([int(h[i:i+2],16)/255 for i in (0,2,4)]))
def ball(g,m,x,y,z,r,h):
    n=5 if r<.4 else 10; sides=8 if r<.4 else 16
    g.ring(m,x,y,[(max(.008,r*S(math.pi*i/n)),z-h*C(math.pi*i/n)) for i in range(n+1)],sides)
def land(g,x,y,rx,ry,z,depth,phase,mat='moss_stone'):
    n=64
    def p(a,f,h):
        w=1+.11*S(3*a+phase)+.055*C(7*a-phase)
        return(x+rx*f*C(a)*w,y+ry*f*S(a)*w,z+h)
    for i in range(n):
        a,b=i*T/n,(i+1)*T/n
        # Partition the surface into irregularly shaded cells, not a flat polygon fan.
        for j in range(14):
            f0,f1=j/14,(j+1)/14
            tone=.55*S(i*.91+j*1.36+phase)+.45*C(j*.65-i*.44)
            shade=mat if abs(tone)<.38 else mat+('_light' if tone>0 else '_dark')
            g.face(shade,p(a,f0,0),p(a,f1,0),p(b,f1,0),p(b,f0,0))
        g.face('basalt',p(a,1,0),p(a,.85,-depth*.4),p(b,.85,-depth*.4),p(b,1,0))
        g.face('basalt',p(a,.85,-depth*.4),p(a,.40,-depth*(.85+.15*S(7*a))),p(b,.40,-depth*(.85+.15*S(7*b))),p(b,.85,-depth*.4))
        g.face('basalt',(x,y,z-depth),p(b,.40,-depth*(.85+.15*S(7*b))),p(a,.40,-depth*(.85+.15*S(7*a))))
def slab(g,x,y,z,w,d,h=.4):
    g.box('basalt',x,y,z,w,d,h-.14);g.box('sandstone',x,y,z+h-.14,w+.16,d+.16,.14)
def path(g,x,y,z,w,d):
    for i in range(max(2,int(d))):g.box('sandstone',x,y-d/2+(i+.5)*d/max(2,int(d)),z,w,d/max(2,int(d))-.045,.15)
    for s in (-1,1):g.box('white_marble',x+s*w/2,y,z,.15,d,.19)
def stairs(g,x,y,z,w,n,run=.55,rise=.25):
    for i in range(n):g.box('sandstone',x,y+i*run,z+i*rise,w,run+.02,rise+.17)
def column(g,x,y,z,h,r=.22):
    g.box('sandstone',x,y,z,r*3,r*3,.2);g.ring('white_marble',x,y,[(r*1.3,z+.2),(r,z+.4),(r*.9,z+h-.2),(r*1.4,z+h)],12)
def dome(g,x,y,z,r):
    g.ring('gold',x,y,[(r+.12,z),(r+.12,z+.18)],32)
    g.ring('patina_copper',x,y,[(max(.02,r*C(i*math.pi/24)),z+.18+r*.85*S(i*math.pi/24)) for i in range(13)],32)
    for j in range(12):
        a=j*T/12
        for i in range(8):
            def p(k):return(x+(r+.03)*C(k*math.pi/16)*C(a),y+(r+.03)*C(k*math.pi/16)*S(a),z+.18+r*.85*S(k*math.pi/16))
            g.rod('gold',p(i),p(i+1),.045)
    g.ring('gold',x,y,[(.23,z+r*.85+.18),(.23,z+r*.85+.5),(.02,z+r*.85+1)],10)
def arch(g,x,y,z,w,h):
    r=w/2;spring=h-r
    for s in (-1,1):g.box('gold',x+s*(r+.12),y,z,.24,.25,spring)
    for i in range(12):
        a,b=i*math.pi/12,(i+1)*math.pi/12
        g.rod('gold',(x+r*C(a),y,z+spring+r*S(a)),(x+r*C(b),y,z+spring+r*S(b)),.12)
def building(g,x,y,z,w,d,h,style='dome',open=False):
    slab(g,x,y,z,w+.7,d+.7);z+=.4
    if open:
        for a in (-.42,0,.42):
            for b in (-.42,.42):column(g,x+a*w,y+b*d,z,h)
    else:
        g.box('white_marble',x,y,z,w,d,h)
        for i in range(max(3,int(w/1.8))):
            xx=x-w/2+(i+.5)*w/max(3,int(w/1.8));g.box('window',xx,y-d/2-.04,z+h*.23,.72,.08,h*.55);arch(g,xx,y-d/2-.13,z+h*.20,.94,h*.66)
        for s in (-1,1):
            for i in range(max(2,int(d/2))):g.box('window',x+s*(w/2+.04),y-d/2+(i+.5)*d/max(2,int(d/2)),z+h*.3,.08,.7,h*.4)
    g.box('sandstone',x,y,z+h,w+.35,d+.35,.32)
    if style=='dome':dome(g,x,y,z+h+.32,min(w,d)*.45)
    elif style=='roof':roof(g,x,y,z+h+.32,w*.56)
    else:g.box('gold',x,y,z+h+.32,w+.25,d+.25,.1)
def spire(g,x,y,z,h,r=2):
    g.ring('white_marble',x,y,[(r*1.22,z),(r*1.22,z+.6),(r,z+1),(r*.84,z+h*.75),(r,z+h*.78)],12)
    for i in range(5):
        zz=z+1+i*h*.13;g.ring('gold',x,y,[(r*(1-.032*i),zz),(r*(1-.032*i),zz+.14)],12)
        for j in range(8):a=j*T/8;g.rod('window',(x+r*.93*C(a),y+r*.93*S(a),zz+.25),(x+r*.93*C(a),y+r*.93*S(a),zz+h*.10),.075)
    g.ring('patina_copper',x,y,[(r,z+h*.78),(r*.65,z+h*.87),(.035,z+h*1.1)],12)
    g.rod('gold',(x,y,z+h),(x,y,z+h*1.18),.09,.02)
def tree(g,x,y,z,s=1,palm=False):
    g.rod('wood',(x,y,z),(x+.2*s,y,z+2.9*s),.20*s,.08*s)
    for i in range(8):
        a=i*T/8
        if palm:
            for j in range(5):
                def p(t,u):return(x+.2*s+2.2*s*t*C(a)-u*.4*s*S(math.pi*t)*S(a),y+2.2*s*t*S(a)+u*.4*s*S(math.pi*t)*C(a),z+2.9*s+s*(1.1*S(math.pi*t)-.4*t))
                g.face('foliage',p(j/5,-1),p((j+1)/5,-1),p((j+1)/5,1),p(j/5,1))
        else:
            xx=x+.75*s*C(a);yy=y+.75*s*S(a);zz=z+(2.5+.5*S(i*2))*s
            g.rod('wood',(x,y,z+1.5*s),(xx,yy,zz),.08*s,.025*s);ball(g,'foliage' if i%3 else 'moss_stone',xx,yy,zz,.65*s,.8*s)
def lamps(g,x,y,z,n=5):
    for i in range(n):
        xx=x+i*2.3;g.ring('gold',xx,y,[(.25,z),(.14,z+.3),(.10,z+1.3),(.28,z+1.4)],10);ball(g,'window',xx,y,z+1.65,.19,.28)
def pool(g,x,y,z,r,stretch=.7):
    g.ring('sandstone',x,y,[(r+.4,z),(r+.4,z+.35),(r,z+.35),(r,z+.12)],48,stretch)
    g.ring('water',x,y,[(r,z+.13),(r,z+.19)],48,stretch)
    for j in range(7):a=j*T/7;ball(g,'cherry',x+r*.6*C(a),y+r*.6*stretch*S(a),z+.28,.23,.13)
def falls(g,x,y,z,w,h):
    for i in range(14):
        def p(t,s):return(x+s*w,y-.9*t-.22*S(math.pi*t),z-h*t)
        g.face('water',p(i/14,-.5),p(i/14,.5),p((i+1)/14,.5),p((i+1)/14,-.5))
    for j in range(5):g.rod('white_marble',(x+w*(j/5-.4),y-.05,z-.1),(x+w*(j/5-.4),y-1,z-h),.045)
def pyramid(g,x,y,z,w,n):
    for i in range(n):
        ww=w*(1-.08*i);zz=z+i*1.18;g.box('sandstone',x,y,zz,ww,ww*.86,1.15);g.box('gold',x,y,zz+1.06,ww+.1,ww*.86+.1,.12)
        for j in range(max(4,int(ww/1.3))):g.box('basalt',x-ww/2+(j+.5)*ww/max(4,int(ww/1.3)),y-ww*.43-.02,zz+.2,.065,.05,.7)
    stairs(g,x,y-w*.46-1,z,w*.24,n*5,.20,.235);building(g,x,y,z+n*1.18,w*.26,w*.25,2,'flat')
def temple(g,x,y,z,w,n,gate=True):
    d=w*.53 if gate else w;g.box('basalt',x,y,z,w+.8,d+.8,.6)
    if gate:
        for s in (-1,1):g.box('sandstone',x+s*w*.29,y,z+.6,w*.42,d,3)
    else:g.box('sandstone',x,y,z+.6,w,d,3)
    g.box('white_marble',x,y,z+3.6,w,d,.48)
    for i in range(n):
        ww=w*(1-.073*i);dd=d*(1-.062*i);zz=z+4.08+i*1.02;g.box('sandstone',x,y,zz,ww,dd,.88);g.box('white_marble',x,y,zz+.85,ww+.28,dd+.28,.17)
        count=max(3,int(ww/1.05))
        for j in range(count):
            xx=x-ww/2+(j+.5)*ww/count
            for s in (-1,1):
                yy=y+s*(dd/2+.03);g.box('basalt',xx,yy,zz+.14,.55,.15,.54);g.ring('white_marble',xx,yy,[(.18,zz+.14),(.25,zz+.44),(.14,zz+.57)],8,.65);ball(g,'sandstone',xx,yy,zz+.67,.12,.13);g.box('gold',xx,yy,zz+.77,.40,.28,.09)
    zz=z+4.08+n*1.02;ww=w*(1-.073*(n-1))
    if not gate:
        g.ring('sandstone',x,y,[(ww*.55,zz),(ww*.57,zz+.24),(ww*.49,zz+.62),(ww*.30,zz+1.05),(.18,zz+1.20)],8)
        g.ring('gold',x,y,[(.20,zz+1.2),(.32,zz+1.5),(.035,zz+2)],12)
    else:
        for j in range(7):g.ring('gold',x+(j-3)*ww/8,y,[(.17,zz),(.24,zz+.32),(.03,zz+.72)],10)
def petals(g,x,y,z,r,n):
    for i in range(n):
        a=i*T/n
        def p(t,u):
            rr=r*(.15+.85*S(t*1.28));ww=r*.24*S(math.pi*t)**.7*u
            return(x+rr*C(a)-ww*S(a),y+rr*S(a)+ww*C(a),z+r*(.12*t+.7*t*t)+.36*u*u*S(math.pi*t))
        for j in range(16):
            for k in range(8):g.face('cherry' if n==12 else 'white_marble',p(j/16,k/4-1),p((j+1)/16,k/4-1),p((j+1)/16,(k+1)/4-1),p(j/16,(k+1)/4-1))
            g.rod('gold',p(j/16,0),p((j+1)/16,0),.035)
def maze(g,x,y,z,r,h,phase):
    for i in range(72):
        if (i+phase)%24 in (0,1,2):continue
        a,b=i*T/72,(i+1)*T/72
        def p(t,rr,zz):return(x+rr*C(t),y+rr*S(t),zz)
        g.face('white_marble',p(a,r-.28,z),p(b,r-.28,z),p(b,r-.28,z+h),p(a,r-.28,z+h));g.face('white_marble',p(a,r+.28,z),p(b,r+.28,z),p(b,r+.28,z+h),p(a,r+.28,z+h));g.face('gold',p(a,r-.28,z+h),p(b,r-.28,z+h),p(b,r+.28,z+h),p(a,r+.28,z+h))
def glass(g,x,y,z,w,h,twist):
    def p(i,j):t=i/20;a=j*T/8+twist*t;rr=w*.5*(1-.32*t);return(x+rr*C(a),y+rr*S(a),z+h*t)
    for i in range(20):
        for j in range(8):
            g.face('patina_copper',p(i,j),p(i,j+1),p(i+1,j+1),p(i+1,j));g.rod('white_marble',p(i,j),p(i+1,j),.04)
            if i%2==0:g.rod('window',p(i+1,j),p(i+1,j+1),.05)
    g.face('gold',*[p(20,j) for j in range(8)])
def market(g,x,y,z,phase):
    for a in (-2,2):
        for b in (-1.7,1.7):g.rod('wood',(x+a,y+b,z),(x+a,y+b,z+2.8),.11)
    for i in range(20):
        a,b=i*T/20,(i+1)*T/20;g.face('cherry' if (i+phase)%3 else 'patina_copper',(x,y,z+4.1),(x+2.7*C(a),y+2.3*S(a),z+2.8),(x+2.7*C(b),y+2.3*S(b),z+2.8))
    g.box('wood',x,y,z+.3,3.5,1.9,.7)
    for i in range(6):ball(g,'gold' if i%2 else 'amethyst',x+(i-2.5)*.48,y,z+1.23,.19,.22)
def ring(g,x,y,z,r):ring_vertical(g,x,y,z,r,.12,.20)
# The twelve scenes have independent footprints and construction programs.
def world(key,s):
    g=Geometry()
    if key=='sol':
        if s==0:land(g,0,0,29,23,0,3,1,'sandstone');slab(g,2,7,0,27,23,.8)
        if s==1:path(g,2,-8,.05,5,20)
        if s==2:pool(g,-17,-8,.05,4)
        if s==3:
            for x,y in [(-20,1),(-19,10),(18,-8),(21,2)]:tree(g,x,y,.05,1,True)
        if s==4:
            for x,y in [(-13,-3),(13,-4),(-12,15)]:building(g,x,y,.1,6,5,2.6,'flat')
        if s==5:pyramid(g,2,7,.8,20,8)
        if s==6:lamps(g,-10,-16,.1,10)
        if s==7:
            for x in (-13,13):building(g,x,-11,.1,7,5,3,'flat',True)
        if s==8:pyramid(g,-17,10,.15,10,5)
        if s==9:pyramid(g,17,10,.15,9,4)
        if s==10:building(g,4,-16,.1,11,4,4,'flat',True)
        if s==11:
            g.rod('gold',(2,7,11),(2,7,17),.20);ball(g,'gold',2,7,15.6,1.65,1.65)
            for i in range(12):a=i*T/12;g.rod('gold',(2+1.8*C(a),7,15.6+1.8*S(a)),(2+2.5*C(a),7,15.6+2.5*S(a)),.10,.025)
        if s==12:
            for x in (-7,11):g.ring('gold',x,17,[(1.1,.8),(.9,1.4),(.62,6),(.10,7.2)],8)
    elif key=='jade':
        if s==0:
            land(g,-9,3,19,21,0,10,2);land(g,12,8,10,13,5,15,1);land(g,-10,14,9,8,8,13,4)
            for x,y,h,r in [(-18,10,17,5),(-4,13,20,5),(14,12,19,4),(18,2,12,4)]:g.ring('moss_stone',x,y,[(r,-1),(r*.86,h*.45),(r*.56,h*.80),(r*.24,h)],18,.72,.3)
        if s==1:path(g,-9,-6,.15,3,16)
        if s==2:falls(g,11,-3,5,3,10);pool(g,-16,-8,.2,4)
        if s==3:
            for x,y,z in [(-20,-4,0),(-6,-12,0),(13,7,5),(15,1,5),(-14,15,8)]:tree(g,x,y,z,1.1)
        if s==4:pagoda(g,-10,-3,.1,3.3,2)
        if s==5:pagoda(g,-10,14,8,3.6,5)
        if s==6:lamps(g,-17,-10,.1,6)
        if s==7:sky_bridge(g,-1,5,0,8,5,5,2.1)
        if s==8:pagoda(g,13,7,5,3,3)
        if s==9:building(g,-18,1,.1,6,5,3,'roof',True)
        if s==10:stairs(g,-9,4,.1,3,24,.28,.31)
        if s==11:pagoda(g,18,2,12,1.9,2)
        if s==12:building(g,-4,13,20,3,3,2.5,'roof',True)
    elif key=='chola':
        if s==0:land(g,0,0,30,25,0,2.8,2);slab(g,0,5,0,35,27,.62)
        if s==1:path(g,0,-11,.12,5,19)
        if s==2:
            x,y=18,-9;g.box('water',x,y,.17,11,8,.10)
            for i in range(5):
                for a in (-1,1):
                    g.box('sandstone',x+a*(5.4+i*.48),y,.16+i*.22,.52,8+2*i*.48,.25);g.box('sandstone',x,y+a*(4+i*.48),.16+i*.22,11+2*i*.48,.52,.25)
            for j in range(7):ball(g,'cherry',x-3+j*.98,y+.4*S(j),.37,.25,.14)
        if s==3:
            for x,y in [(-23,-5),(-21,3),(-22,12),(23,4),(21,13),(-12,-17)]:tree(g,x,y,.12,1.25,True)
        if s==4:
            for x in (-12,12):building(g,x,1,.64,7,5,3.4,'flat',True)
        if s==5:temple(g,0,-5,.64,12,9)
        if s==6:lamps(g,-13,-14,.14,5);lamps(g,3,-14,.14,5)
        if s==7:
            for x in (-16,16):
                for y in (5,9,13,17):column(g,x,y,.64,3,.34)
                g.box('sandstone',x,11,3.64,2.4,16,.48)
        if s==8:temple(g,0,12,.64,10,8,False)
        if s==9:
            for x in (-10,10):temple(g,x,13,.64,5,4,False)
        if s==10:building(g,-15,-12,.15,8,7,3.8,'flat',True)
        if s==11:
            for x in (-17.5,17.5):g.box('sandstone',x,5,.64,1,27,2)
            g.box('sandstone',0,18,.64,35,1,2)
        if s==12:temple(g,0,18,.64,8,6);g.ring('gold',0,5,[(.7,.65),(.38,1.3),(.16,6.4),(.03,7.2)],16)
    elif key=='emerald':
        if s==0:
            land(g,0,0,29,25,0,8,3)
            for i in range(4):slab(g,-2,7+i,0,27-i*5,20-i*3,2+i*2)
        if s==1:stairs(g,-2,-11,.1,5,20,.43,.20)
        if s==2:falls(g,-15,-9,2,4,9);pool(g,10,-12,.15,5)
        if s==3:
            for i in range(15):a=i*T/15;tree(g,23*C(a),19*S(a),.15,1.2,i%3==0)
        if s==4:
            for x in (-10,7):building(g,x,2,2,6,4,3,'flat')
        if s==5:pyramid(g,-2,10,8,10,5)
        if s==6:lamps(g,-9,-7,.2,8)
        if s==7:
            for x in (-10,6):stairs(g,x,-1,.2,2.3,24,.4,.27)
        if s==8:
            for x,y in [(-19,7),(17,5),(15,14)]:pyramid(g,x,y,.3,7,3)
        if s==9:
            for i in range(20):tree(g,-11+i%10*2.1,4+i//10*8,4 if i<10 else 6,.64)
        if s==10:building(g,13,-10,.25,7,5,3,'flat',True)
        if s==11:falls(g,9,1,4,2.6,4)
        if s==12:building(g,-2,10,17.5,5,4,3,'flat',True);ring(g,-2,10,22,2.2)
    elif key=='lotus':
        if s==0:land(g,0,0,29,24,0,4,1,'water');g.ring('white_marble',0,3,[(10,.1),(10,.75)],48)
        if s==1:
            for j in range(45):a=j*T/45;g.ring('white_marble',14*C(a),3+14*S(a),[(.85,.12),(.85,.34)],8)
        if s==2:
            for x,y in [(-18,-8),(18,0),(1,-16)]:pool(g,x,y,.2,4)
        if s==3:
            for i in range(12):a=i*T/12;tree(g,19*C(a),15*S(a),.18,.65,True)
        if s==4:
            for x,y in [(-14,10),(15,11)]:building(g,x,y,.3,6,5,3,'dome',True)
        if s==5:petals(g,0,3,.8,12,12)
        if s==6:lamps(g,-12,-12,.2,10)
        if s==7:
            for i in range(6):a=i*T/6;g.ring('white_marble',11*C(a),3+11*S(a),[(2,.25),(2,.8)],24);column(g,11*C(a),3+11*S(a),.8,2.6)
        if s==8:petals(g,0,3,1.2,8,9)
        if s==9:
            for x,y in [(-19,4),(19,-5),(0,18)]:building(g,x,y,.3,4,4,2.8,'dome',True)
        if s==10:dome(g,0,3,2,3.5)
        if s==11:ring(g,0,3,9,6.5)
        if s==12:g.ring('gold',0,3,[(.8,5),(.65,8),(.12,13)],16);ball(g,'window',0,3,12,.95,1.4)
    elif key=='arcane':
        if s==0:land(g,0,0,25,24,0,8,5);slab(g,4,9,0,23,17,2)
        if s==1:path(g,2,-7,.16,4,19)
        if s==2:pool(g,-15,-8,.2,4)
        if s==3:
            for x,y in [(-17,-2),(-18,9),(15,-8),(17,3),(10,17)]:tree(g,x,y,.2)
        if s==4:building(g,-12,4,.2,9,8,6,'roof')
        if s==5:building(g,4,9,2,12,9,10,'flat');spire(g,4,9,12.8,14,2.5)
        if s==6:lamps(g,-10,-15,.2,9)
        if s==7:
            for x in (-5,12):building(g,x,-6,.2,6,6,3.5,'dome',True)
        if s==8:spire(g,-10,10,.2,15,2.2);ring(g,-10,10,17,3.8)
        if s==9:
            for x in (-3,11):spire(g,x,13,2,14,1.8)
        if s==10:building(g,15,2,.2,6,8,6,'dome')
        if s==11:ring(g,4,9,23,6)
        if s==12:ball(g,'amethyst',4,9,30,1.6,2.8);ring(g,4,9,29,4)
    elif key=='moonlit':
        if s==0:land(g,0,0,28,25,0,7,6);g.ring('sandstone',1,6,[(17,.1),(17,.75)],56)
        if s==1:path(g,1,-11,.1,4,20)
        if s==2:pool(g,0,-15,.15,7)
        if s==3:
            for x,y in [(-20,-5),(-20,7),(19,0),(17,14)]:tree(g,x,y,.1,1.2)
        if s==4:maze(g,1,6,.76,15,2.1,0)
        if s==5:maze(g,1,6,.76,11,2.6,8)
        if s==6:lamps(g,-12,-9,.1,10)
        if s==7:maze(g,1,6,.76,7.7,2.9,16)
        if s==8:
            for x in (-14,14):building(g,x,-9,.2,6,5,3,'dome',True)
        if s==9:building(g,1,9,.76,8,7,6,'dome')
        if s==10:
            for x in (-9,10):spire(g,x,14,.76,11,1.4)
        if s==11:
            for i in range(24):
                a=.45+i*4.6/24;b=.45+(i+1)*4.6/24
                g.rod('gold',(1+2.8*C(a),9,13.5+2.8*S(a)),(1+2.8*C(b),9,13.5+2.8*S(b)),.15)
        if s==12:building(g,1,-17,.3,6,5,4,'dome',True);ball(g,'window',1,9,16,1.1,1.1)
    elif key=='celestial':
        if s==0:land(g,0,5,20,17,8,14,5);land(g,-19,-8,9,7,1,9,3);land(g,19,-4,9,7,3,10,1)
        if s==1:path(g,0,0,8.1,4,16)
        if s==2:falls(g,0,-10,8,4,14);falls(g,19,-10,3,2.3,8)
        if s==3:
            for x,y,z in [(-12,2,8),(12,1,8),(-20,-7,1),(20,-4,3)]:tree(g,x,y,z)
        if s==4:building(g,-19,-8,1.1,6,5,3.6,'dome',True)
        if s==5:building(g,0,6,8,14,10,8,'dome')
        if s==6:lamps(g,-8,-3,8.1,7)
        if s==7:sky_bridge(g,-15,-2,8,-19,-6,1.2,2.8)
        if s==8:building(g,19,-4,3.1,8,7,5,'dome')
        if s==9:
            for x,y in [(-7,9),(7,9),(0,14)]:spire(g,x,y,8,17,1.8)
        if s==10:land(g,0,21,8,6,16,8,3);building(g,0,21,16,5,5,3,'dome',True)
        if s==11:ring(g,0,6,22,10)
        if s==12:spire(g,0,6,20,14,2.5)
    elif key=='skyglass':
        if s==0:land(g,0,0,29,24,0,7,1,'basalt');slab(g,0,0,.1,37,27,.8)
        if s==1:
            for x in (-9,0,9):path(g,x,0,.95,2.8,24)
        if s==2:pool(g,0,-15,.25,6)
        if s==3:
            for x,y in [(-20,-9),(-20,6),(20,-9),(20,6)]:tree(g,x,y,.2,.85)
        if s==4:glass(g,-12,-5,.95,6,12,.4);glass(g,12,-4,.95,5,15,-.3)
        if s==5:glass(g,0,6,.95,9,28,1.2)
        if s==6:lamps(g,-12,-11,1,10)
        if s==7:
            for x in range(-18,19,3):g.rod('gold',(x,-7,1),(x,-7,5),.14)
            g.box('patina_copper',0,-7,5,37,1.3,.3)
        if s==8:
            for x,y,h in [(-12,7,20),(13,9,23),(0,-8,13)]:glass(g,x,y,.95,6,h,-.35)
        if s==9:glass(g,-5,12,.95,4,18,.5);glass(g,6,13,.95,4,19,-.5)
        if s==10:building(g,19,0,.25,6,5,4,'flat',True)
        if s==11:
            for x in (-5,5):g.rod('window',(x,6,23),(0,6,29),.12,.06)
        if s==12:g.ring('window',0,6,[(.8,29),(.5,34),(.04,38)],10)
    elif key=='bazaar':
        if s==0:land(g,-12,1,15,23,0,5,3);land(g,13,4,13,20,0,5,5);g.box('water',0,0,-.4,12,43,.35)
        if s==1:path(g,-8,0,.12,3,32);path(g,8,4,.12,3,26)
        if s==2:pool(g,-14,-12,.15,4)
        if s==3:
            for x,y in [(-20,8),(-20,-5),(18,12),(18,-8)]:tree(g,x,y,.1,1,True)
        if s==4:
            for i in range(4):market(g,-14,-6+i*5,.15,i)
        if s==5:building(g,13,11,.2,12,8,6,'dome')
        if s==6:lamps(g,-21,-16,.2,6)
        if s==7:
            for i in range(3):market(g,13,-11+i*6,.15,i+1)
        if s==8:spire(g,-16,12,.2,13,2);ring(g,-16,12,15,3.3)
        if s==9:
            for x,y in [(-19,4),(20,5)]:building(g,x,y,.2,5,5,4,'dome',True)
        if s==10:building(g,-13,17,.2,7,5,4,'dome')
        if s==11:ring(g,13,11,12,4.8)
        if s==12:
            for i in range(5):g.ring('amethyst',13+(i-2)*1.3,11,[(.65,12),(.85,13),(.1,17+2*(2-abs(i-2)))],6)
    elif key=='infinity':
        if s==0:land(g,3,8,20,17,9,14,6);land(g,-8,-12,13,8,0,8,5);land(g,-20,3,7,6,5,10,1)
        if s==1:path(g,-8,-12,.1,4,12)
        if s==2:falls(g,3,-8,9,3.2,14)
        if s==3:
            for x,y,z in [(-13,-12,0),(13,6,9),(-6,10,9)]:tree(g,x,y,z,1.2)
        if s==4:building(g,-8,-12,.1,7,6,3.5,'flat',True)
        if s==5:building(g,3,8,9,13,10,10,'flat');spire(g,3,8,19.8,18,3)
        if s==6:lamps(g,-13,-17,.2,6)
        if s==7:
            for i in range(65):t=i/65;a=-math.pi/2+t*math.pi*1.25;g.box('sandstone',3+12*C(a),2+12*S(a),t*9,2.9,1.8,.25)
        if s==8:
            for x,y in [(-3,12),(10,12),(-6,4),(13,4)]:spire(g,x,y,9,15,1.65)
        if s==9:building(g,-20,3,5,7,6,5,'flat');ring(g,-20,3,13,5)
        if s==10:
            for x in (-2,8):spire(g,x,8,19.8,12,1.4)
        if s==11:ring(g,3,8,31,11)
        if s==12:ball(g,'amethyst',3,8,41,1.2,3);ring(g,3,8,39,4.5)
    else:
        if s==0:land(g,9,10,20,17,10,15,4);land(g,-19,-4,13,10,0,11,2);land(g,15,-13,12,8,3,10,6)
        if s==1:path(g,9,5,10.1,4,16)
        if s==2:falls(g,9,-5,10,4,14);falls(g,15,-20,3,3,11)
        if s==3:
            for x,y,z in [(0,5,10),(18,8,10),(19,-12,3),(-22,-7,0)]:tree(g,x,y,z)
        if s==4:
            building(g,-19,-4,.1,12,8,5,'dome')
            for x in (-24,-20,-16):g.ring('wood',x,0,[(.65,.2),(.65,9),(.8,9.4)],16)
            ring(g,-19,-8,4,3)
        if s==5:building(g,9,10,10,13,10,8,'dome')
        if s==6:lamps(g,2,0,10.2,7)
        if s==7:sky_bridge(g,13,-2,10,15,-9,3,2.7)
        if s==8:
            for x in (10,20):building(g,x,-13,3.1,5,5,4,'dome',True)
        if s==9:
            for x,y in [(2,13),(16,13),(9,19)]:spire(g,x,y,10,17,1.7)
        if s==10:spire(g,9,10,20,18,2.9)
        if s==11:ring(g,9,10,29,14)
        if s==12:
            for i in range(8):
                a=i*T/8
                for j in range(18):
                    def p(k):t=k/18;return(9+(5+3*S(t*math.pi))*C(a),10+(5+3*S(t*math.pi))*S(a),23+14*t)
                    g.rod('gold',p(j),p(j+1),.23,.16)
            ball(g,'window',9,10,41,1.4,2.2)
    return g


def scenery(g,key,s):
    rng=random.Random(4271+KEYS.index(key)*71+s)
    # Local architectural ornament and landscaping; placement is adapted to the map.
    if s==0:
        # Natural exposed stone chips at the front and sides, away from major structures.
        specs={'sol':(0,0,25,18,0),'jade':(-9,3,16,17,0),'chola':(0,0,26,20,0),'emerald':(0,0,25,21,0),'lotus':(0,3,8,8,.75),'arcane':(0,0,21,19,0),'moonlit':(0,0,24,20,0),'celestial':(0,5,17,13,8),'skyglass':(0,0,25,20,0),'bazaar':(-12,1,12,18,0),'infinity':(3,8,17,13,9),'aether':(9,10,17,13,10)}
        x,y,rx,ry,z=specs[key]
        for i in range(50):
            a=T*i/50;xx=x+rx*C(a);yy=y+ry*S(a);r=rng.uniform(.23,.64)
            g.ring('sandstone' if key in ('sol','chola') else 'basalt',xx,yy,[(r,z-.05),(r*.8,z+r*.35),(r*.45,z+r*.7)],6,.72,a)
    if s==3:
        specs={'sol':(0,-3,21,14,0),'jade':(-9,3,14,15,0),'chola':(0,0,23,17,0),'emerald':(0,0,23,19,0),'lotus':(0,3,9,9,.75),'arcane':(0,0,19,17,0),'moonlit':(0,0,20,18,0),'celestial':(0,5,13,12,8),'skyglass':(0,0,22,17,0),'bazaar':(-12,1,10,14,0),'infinity':(3,8,15,11,9),'aether':(9,10,16,12,10)}
        x,y,rx,ry,z=specs[key]
        for i in range(34):
            a=T*i/34;xx=x+rx*C(a);yy=y+ry*S(a);r=rng.uniform(.30,.70)
            g.ring('foliage',xx,yy,[(r,z),(r*.95,z+.3),(r*.45,z+.65)],9,.76,a)
            if key in ('lotus','moonlit','arcane','jade','aether'):
                for j in range(3):ball(g,'cherry',xx+.22*C(j*2),yy+.22*S(j*2),z+.65,.10,.07)
    if s==8 and key=='chola':
        # Temple courtyard paving and low sculpted stone railings.
        for yy in (4,7,10,13,16):
            for xx in (-14,-8,8,14):g.box('sandstone',xx,yy,.65,1.6,1.6,.10)
        for side in (-1,1):
            for i in range(7):column(g,side*6,-2+i*2,.64,1.0,.15)
    if s==9 and key=='emerald':
        # Creepers spilling down the stepped walls.
        for i in range(36):
            xx=-14+i*.69;yy=-3+.4*S(i);h=2.0+.4*S(i*2)
            for j in range(5):
                a=j/5;b=(j+1)/5;g.rod('foliage',(xx+.18*S(a*7+i),yy,h*(1-a)),(xx+.18*S(b*7+i),yy-.06,h*(1-b)),.065,.04)
    if s==10 and key=='skyglass':
        # Dense lower skyline: varied prism footprints between the main towers.
        for x,y,h in [(-17,2,6),(17,3,7),(-5,-11,5),(5,-11,6),(-18,10,8),(18,10,9)]:glass(g,x,y,.95,3.4,h,.35*S(x))
    if s==8 and key=='bazaar':
        # Low vessels with sail and cargo, deliberately not additional bridge spokes.
        for y in (-12,0,10):
            g.ring('wood',0,y,[(.28,-.04),(1.3,.14),(1.45,.38)],16,1.8)
            g.rod('gold',(0,y,.38),(0,y,2.2),.06)
            g.face('cherry',(0,y,2.2),(0,y+1.25,.7),(0,y,.7))

def animate(m,g,stage,name,delta,seconds):
    idx=m.add(g,stage,name,.022);a=m.doc['animations'][0];i=len(a['samplers']);times=m.data([[0],[seconds/4],[seconds/2],[3*seconds/4],[seconds]],'SCALAR');values=m.data([np.array(delta)*v*.022 for v in (0,.5,1,.5,0)],'VEC3');a['samplers'].append(dict(input=times,output=values,interpolation='LINEAR'));a['channels'].append(dict(sampler=i,target=dict(node=idx,path='translation')))
def motion(m,key):
    rng=random.Random(480+KEYS.index(key))
    loc={'jade':(11,-3,4),'emerald':(-15,-9,1),'celestial':(0,-10,7),'infinity':(3,-8,8),'aether':(9,-5,9),'lotus':(0,-16,.45),'sol':(-17,-8,.45),'chola':(18,-9,.35),'arcane':(-15,-8,.45),'moonlit':(0,-15,.4),'skyglass':(0,-15,.5),'bazaar':(-14,-12,.45)}[key]
    vertical=key in ('jade','emerald','celestial','infinity','aether')
    for st in (0,2,6,12):
        g=Geometry()
        if st==0:
            for i in range(18):
                x,y,z=rng.uniform(-18,18),rng.uniform(-15,15),rng.uniform(2,6)+(8 if key in ('celestial','aether','infinity') else 0)
                ball(g,'cherry' if key in ('lotus','jade') else 'window',x,y,z,.07,.085)
            animate(m,g,st,'V42 ambient particles',(1.8,.9,.45),12)
        elif st==2:
            x,y,z=loc
            for i in range(14):
                xx=x+rng.uniform(-1.1,1.1);yy=y-.10 if vertical else y+rng.uniform(-.6,.6);zz=z-rng.uniform(0,2.5) if vertical else z
                g.rod('white_marble',(xx,yy,zz),(xx,yy-.03,zz-.45) if vertical else (xx+.45,yy,zz),.04)
            animate(m,g,st,'V42 moving water highlights',(0,-.15,-1.1) if vertical else (.6,.3,0),5)
        elif st==6:
            for i in range(8):ball(g,'window',-10+i*2.8,-9,2.4+(8 if key in ('celestial','aether') else 0),.13,.22)
            animate(m,g,st,'V42 lantern drift',(0,.22,.9),8)
        elif key=='aether':
            for x,y,z,l in [(-26,-15,15,10),(24,-7,25,9)]:skyship(g,x,y,z,l)
            animate(m,g,st,'V42 airship flight',(4,1,.6),18)
        else:
            for i in range(16):a=i*T/16;ball(g,'gold' if key in ('sol','chola') else 'amethyst',5*C(a),4+5*S(a),8+.3*S(i),.12,.18)
            animate(m,g,st,'V42 festival lights',(.25,0,.8),9)
    if key=='aether':
        for i in range(5):
            g=Geometry();ball(g,'white_marble',-24+i*2.1,0,10+i*.4,.38,.6);animate(m,g,4,'V42 steam '+str(i),(0,.35,2),9+i)
def regional_motion(m,key):
    # One realm-specific moving feature; no duplicate bridges or model swaps.
    g=Geometry()
    if key in ('arcane','infinity','aether','lotus','celestial'):
        x,y,z,r={'arcane':(4,9,31,2.8),'infinity':(3,8,39,3.0),'aether':(9,10,41,3.3),'lotus':(0,3,12,2.4),'celestial':(0,6,35,2.1)}[key]
        for i in range(72):
            a,b=i*T/72,(i+1)*T/72;g.rod('gold',(r*C(a),r*S(a),.5*S(a)),(r*C(b),r*S(b),.5*S(b)),.075)
        idx=m.add(g,12,'V42 orbiting celestial ornament',.022);node=m.nodes[idx];node['translation']=[x*.022,y*.022,z*.022]
        a=m.doc['animations'][0];i=len(a['samplers']);times=m.data([[0],[6],[12],[18],[24]],'SCALAR');values=m.data([[0,0,S(T*k/8),C(T*k/8)] for k in range(5)],'VEC4');a['samplers'].append(dict(input=times,output=values,interpolation='LINEAR'));a['channels'].append(dict(sampler=i,target=dict(node=idx,path='rotation')))
    elif key=='skyglass':
        g.box('white_marble',-11,-7,5.32,4,1.05,.72);g.box('patina_copper',-11,-7,6.02,3.6,.98,.20)
        for x in (-12,-11,-10):g.box('window',x,-7.53,5.59,.55,.04,.31)
        animate(m,g,7,'V42 elevated transit car',(22,0,0),16)
    elif key=='bazaar':
        g.ring('wood',0,-5,[(.25,.02),(1.15,.2),(1.32,.42)],20,1.6);g.rod('gold',(0,-5,.42),(0,-5,2.7),.08);g.face('cherry',(0,-5,2.65),(0,-3.7,.7),(0,-5,.7));animate(m,g,8,'V42 canal boat',(0,9,0),18)
    elif key in ('sol','chola'):
        for x in (-7,7):
            y=-10;g.rod('gold',(x,y,.2),(x,y,3.8),.07)
            for j in range(10):
                a,b=j/10,(j+1)/10;g.face('cherry',(x+a*1.8,y+.15*S(7*a),3.8-a*.2),(x+b*1.8,y+.15*S(7*b),3.8-b*.2),(x+b*1.8,y+.15*S(7*b),2.6-b*.15),(x+a*1.8,y+.15*S(7*a),2.6-a*.15))
        # Flags move gently as a group; pillars are not affected elsewhere.
        animate(m,g,6,'V42 festival pennants',(0,.11,0),4)
    elif key in ('jade','emerald'):
        for i in range(22):
            a=i*T/22;x=-8+4*C(a);y=-5+3*S(a);z=3+.4*S(i)
            ball(g,'window' if key=='emerald' else 'cherry',x,y,z,.095,.07)
        animate(m,g,3,'V42 forest drift',(1.1,.7,.5),7)
    else:
        for i in range(8):a=i*T/8;ball(g,'window',1+12*C(a),6+12*S(a),3,.12,.23)
        animate(m,g,7,'V42 labyrinth firelights',(0,0,.65),8)

def decorations(m,key):
    spots={'sol':(-17,-12,0),'jade':(-15,-10,.3),'chola':(-20,-11,.15),'emerald':(15,-13,.2),'lotus':(-18,-8,.3),'arcane':(15,-9,.2),'moonlit':(-17,-9,.2),'celestial':(-19,-8,1.1),'skyglass':(-18,-8,.2),'bazaar':(-17,-12,.2),'infinity':(-8,-12,.2),'aether':(15,-13,3.1)}
    x,y,z=spots[key]
    for bit in range(8):
        g=Geometry();xx=x+(bit%4-1.5)*2;yy=y+(bit//4-.5)*2.7
        if bit==0:tree(g,xx,yy,z,.6)
        elif bit==1:lamps(g,xx,yy,z,1)
        elif bit==2:building(g,xx,yy,z,1.6,1.5,1.5,'flat',True)
        elif bit==3:pool(g,xx,yy,z,1)
        elif bit==4:pool(g,xx,yy,z,1);g.ring('water',xx,yy,[(.18,z+.3),(.09,z+1.6)],10)
        elif bit==5:g.rod('gold',(xx,yy,z),(xx,yy,z+2),.08);g.face('cherry',(xx,yy,z+2),(xx+1,yy,z+1.8),(xx+.8,yy,z+1.0),(xx,yy,z+1.1))
        elif bit==6:ball(g,'amethyst',xx,yy,z+1.1,.45,.8);ring(g,xx,yy,z+1.1,.85)
        else:maze(g,xx,yy,z,.8,.5,0)
        idx=m.add(g,4,'V42 decoration '+str(bit),.022);m.nodes[idx]['extras']['anchorDecorBit']=bit

def build(path,key):
    m=Master(path);m.root['children']=[];m.doc['animations']=[dict(name='V42 ambient motion',channels=[],samplers=[])]
    for k in ('matrix','translation','scale'):m.root.pop(k,None)
    m.root['rotation']=[-math.sqrt(.5),0,0,math.sqrt(.5)]
    m.doc['extras']={'anchorRealm':key,'anchorArtVersion':42,'anchorLayout':'individually authored district geometry'}
    pal=PALETTES[KEYS.index(key)].split();cols=dict(zip(['moss_stone','white_marble','patina_copper','wood','gold','foliage','window'],pal));cols.update(basalt=pal[3],sandstone=pal[1],slate_roof=pal[2],water='4c9db8',cherry='dca1b5',amethyst='b285e5')
    if key=='infinity':cols['water']='9677cc'
    for mat in m.doc['materials']:
        name=mat['name'].split('_',1)[-1]
        if name not in cols:continue
        mat.clear();mat.update(name=key+'_'+name,doubleSided=True,pbrMetallicRoughness=dict(baseColorFactor=[*rgb(cols[name]),1.0],roughnessFactor=.72,metallicFactor=.08))
        if name in ('window','amethyst'):mat['emissiveFactor']=[*rgb(cols[name])*.65]
    for name in ('moss_stone','sandstone','water','basalt'):
        for suffix,f in (('_light',1.08),('_dark',.89)):
            mat=name+suffix; material=dict(name=key+'_'+mat,doubleSided=True,pbrMetallicRoughness=dict(baseColorFactor=[*np.clip(rgb(cols[name])*f,0,1),1.0],roughnessFactor=.9,metallicFactor=0))
            if mat in m.materials:m.doc['materials'][m.materials[mat]]=material
            else:m.materials[mat]=len(m.doc['materials']);m.doc['materials'].append(material)
    for st in range(13):
        g=world(key,st);scenery(g,key,st);assert g.parts,(key,st);m.add(g,st,'V42 '+key+' district %02d'%st,.022)
    motion(m,key);regional_motion(m,key);decorations(m,key);m.save(path);bake(path)
    print('REBUILT',key,path.stat().st_size,flush=True)
if __name__=='__main__':
    root=Path(__file__).resolve().parents[1]/'app/src/main/assets/worlds'
    for key in sys.argv[1:] or KEYS:build(root/key/(key+'_master.glb'),key)
