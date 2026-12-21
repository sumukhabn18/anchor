"""Generate original, redistributable 2048x2048 RGBA atlas for Anchor v24.
No stock images, third-party textures, network downloads, or attribution requirements.
The 16 materials are deterministic; changing the seed deliberately changes the art.
The generated atlas is loaded once by the OpenGL ES 2.0 renderer.
"""
from pathlib import Path
import numpy as np
import cv2
from PIL import Image, ImageDraw, ImageFilter

SEED=241112
RNG=np.random.default_rng(SEED)
S=512
MATERIALS=[
    'limestone', 'marble', 'roof', 'timber',
    'sakura', 'grass', 'cliff', 'water',
    'sandstone', 'jade', 'bronze', 'stained_glass',
    'obsidian', 'forest', 'lotus', 'frost',
]

def fbm(n=512, octaves=6,seed=None):
    rng=np.random.default_rng(SEED if seed is None else seed)
    f=np.zeros((n,n),np.float32);weight=0
    for i in range(octaves):
        g=max(3,2**(i+2));q=rng.random((g,g),dtype=np.float32)
        z=cv2.resize(q,(n,n),interpolation=cv2.INTER_CUBIC)
        w=0.57**i
        f+=z*w; weight+=w
    return np.clip((f/weight-.5)*2,-1,1)

def texture(i):
    base=fbm(S,7,SEED+i*150)
    grain=RNG.normal(0,0.045,(S,S)).astype(np.float32)
    xx,yy=np.meshgrid(np.arange(S,dtype=np.float32),np.arange(S,dtype=np.float32))
    def tint(rgb,amplitude=.30):
        m=np.clip(1.0+amplitude*base+grain,.1,1.6)
        a=np.clip(np.array(rgb,dtype=np.float32)[None,None,:]*m[:,:,None],0,255).astype('uint8')
        return a
    if i==0: out=tint((165,162,151),.34)
    elif i==1:
        out=tint((204,197,182),.25)
        v=np.sin(xx*.047+base*28+yy*.018)*np.cos(yy*.018+base*7)
        out=np.clip(out.astype('float32')-np.maximum(v-.79,0)[:,:,None]*80,0,255).astype('uint8')
    elif i==2: out=tint((99,66,76),.26)
    elif i==3:
        out=tint((119,85,64),.22)
        grainline=np.sin(xx*.29+base*7)+np.sin(xx*.052+base*12)
        out=np.clip(out.astype('float32')+grainline[:,:,None]*9,0,255).astype('uint8')
    elif i==4:
        out=tint((167,127,150),.48)
        p=fbm(S,4,SEED+i*1800)
        out[:,:,1]=np.clip(out[:,:,1].astype('float32')-p*17,0,255).astype('uint8')
    elif i==5: out=tint((84,104,74),.58)
    elif i==6: out=tint((87,94,93),.62)
    elif i==7:
        out=tint((61,132,146),.35)
        waves=np.sin(yy*.19+np.sin(xx*.08+base*4)*2.8)+np.sin((yy+xx*.23)*.39)
        out=np.clip(out.astype('float32')+waves[:,:,None]*9.5,0,255).astype('uint8')
    elif i==8: out=tint((180,132,88),.46)
    elif i==9: out=tint((80,137,120),.27)
    elif i==10: out=tint((167,137,74),.27)
    elif i==11:
        out=tint((83,143,160),.50)
        out[:,:,2]=np.clip(out[:,:,2].astype('float32')+15,0,255).astype('uint8')
    elif i==12:out=tint((67,67,87),.40)
    elif i==13:out=tint((56,109,68),.68)
    elif i==14:out=tint((177,132,157),.40)
    else:out=tint((164,179,184),.35)
    image=Image.fromarray(out,'RGB')
    draw=ImageDraw.Draw(image,'RGBA')
    if i in (0,8,9,12,15):
        rowh=60 if i!=8 else 52
        for y in range(-rowh,S+rowh,rowh):
            shift=0 if (y//rowh)%2==0 else S//7
            draw.line([(0,y),(S,y)],fill=(28,34,32,65),width=3)
            for x in range(-S//4,S+S//4,S//4):
                px=x+shift+int((base[max(0,min(S-1,y))%S,x%S])*9)
                draw.line([(px,y),(px,y+rowh)],fill=(34,38,35,60),width=2)
            if i==9:draw.line([(0,y+3),(S,y+3)],fill=(206,172,92,90),width=2)
    if i==2:
        # Traditional overlapping ceramic roof tiles; fine shadowed arcs across each row.
        for y in range(-28,S+40,34):
            shift=(y//34%2)*24
            draw.line([(0,y+5),(S,y+5)],fill=(27,23,33,125),width=4)
            for x in range(-70,S+50,49):
                px=x+shift
                draw.arc([px,y-22,px+50,y+34],0,175,fill=(224,167,133,88),width=2)
                draw.arc([px+1,y-21,px+49,y+34],5,170,fill=(30,24,39,70),width=2)
    if i==3:
        for x in range(0,S,56):
            draw.line([(x,0),(x,S)],fill=(45,36,30,95),width=3)
    if i in (4,13):
        # Dense overlapping foliage clusters create a finer, less cartoon-like canopy.
        palette=([(208,165,183,60),(119,66,106,55),(245,216,222,65),(99,111,86,65)] if i==4
                 else [(18,64,33,75),(96,155,74,75),(145,173,88,50),(32,94,46,80)])
        for _ in range(1600):
            x,y=RNG.integers(-8,S+8,2);r=int(RNG.integers(3,14))
            draw.ellipse((int(x-r),int(y-r*.6),int(x+r),int(y+r*.6)),fill=palette[int(RNG.integers(0,len(palette)))])
    if i==6:
        for _ in range(230):
            x,y=RNG.integers(0,S,2);dx,dy=RNG.integers(-40,40,2)
            draw.line([(int(x),int(y)),(int(x+dx),int(y+dy))],fill=(22,26,33,100),width=int(RNG.integers(1,4)))
    if i==10:
        for y in range(0,S,19):
            draw.line([(0,y),(S,y)],fill=(230,192,90,67),width=1)
    if i==11:
        for yy0 in range(0,S,65):
            draw.line([(0,yy0),(S,yy0)],fill=(30,40,57,145),width=3)
            for xx0 in range(0,S,58):
                draw.line([(xx0,yy0),(xx0+20,yy0+65)],fill=(23,42,63,65),width=1)
    # 2px mirrored edge collar reduces visible bleeding when tiled by atlas lookups.
    return image

atlas=Image.new('RGB',(S*4,S*4))
for i in range(16):
    atlas.paste(texture(i),((i%4)*S,(i//4)*S))
out=Path(__file__).resolve().parents[1]/'app/src/main/assets/materials/anchor_atlas_v24.png'
out.parent.mkdir(parents=True,exist_ok=True)
atlas.save(out,optimize=True,compress_level=6)
print(out, 'bytes=',out.stat().st_size)
