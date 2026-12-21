"""Offline painter's-algorithm reference render of actual IslandMesh triangles.
Not a device screenshot. No external images or copied art.
"""
import subprocess,math,os,numpy as np
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
root=Path(__file__).resolve().parent.parent
classes=root/'build'/'preview-classes';classes.mkdir(parents=True,exist_ok=True)
src=root/'app/src/main/java/com/anchor/focus'
subprocess.run(['javac','-d',str(classes),str(src/'RealmCatalog.java'),str(src/'IslandMesh.java'),str(src/'WorldCatalog.java'),str(root/'tools/WorldPreviewMesh.java')],check=True)
output=root/'assets/previews';output.mkdir(parents=True,exist_ok=True)
for mode in ['barren','restored','elysium']:
    target=output/f'world_{mode}_progression.png';raw=classes/f'{mode}.bin'
    subprocess.run(['java','-cp',str(classes),'com.anchor.focus.WorldPreviewMesh',str(raw),mode],check=True)
    ar=np.fromfile(raw,dtype='>f4').astype('f4').reshape(-1,3,10)
    pos=ar[:,:,:3]
    colors=ar[:,:,3:6].mean(axis=1).clip(0,1)
    normal=ar[:,:,6:9].mean(axis=1)
    # Oblique isometric camera akin to the Android renderer's 3/4 view
    az=math.radians(40);el=math.radians(34)
    cam=np.array([math.cos(el)*math.sin(az),math.sin(el),math.cos(el)*math.cos(az)],dtype='f4')
    right=np.cross(np.array([0,1,0],dtype='f4'),cam);right/=np.linalg.norm(right)
    up=np.cross(cam,right);up/=np.linalg.norm(up)
    u=pos@right;v=pos@up;d=pos@cam
    W,H=1120,860
    scale=125
    x=W/2+u*scale;y=H*.58-v*scale
    depth=d.mean(axis=1)
    order=np.argsort(depth)
    top,bottom=(16,44,54),(140,190,200)
    img=Image.new('RGB',(W,H));pixels=img.load()
    for yy in range(H):
        t=yy/H;col=tuple(int(top[k]*(1-t)+bottom[k]*t) for k in range(3))
        for xx in range(W):pixels[xx,yy]=col
    dr=ImageDraw.Draw(img)
    for j in order:
        xy=[(float(x[j,i]),float(y[j,i])) for i in range(3)]
        if max(a for a,b in xy)<0 or min(a for a,b in xy)>W or max(b for a,b in xy)<0 or min(b for a,b in xy)>H:continue
        n=normal[j];lit=np.clip(.67+.38*(n@np.array([.4,.9,.1])),.5,1.1)
        rgb=tuple(int(min(255,c*255*lit)) for c in colors[j])
        dr.polygon(xy,fill=rgb)
    # Editorial overlay is separate from the geometry.
    dr.rounded_rectangle((25,25,580,104),radius=21,fill=(12,31,35))
    dr.text((48,40),f'ANCHOR WORLD  |  {"ELYSIAN SANCTUARY — FINAL REALM" if mode=="elysium" else "WORLD RESTORED" if mode=="restored" else "THE BARREN BEGINNING"}',fill=(208,243,225),stroke_width=0)
    dr.text((35,H-36),'Original procedural geometry • offline reference preview, not a phone screenshot',fill=(245,250,245))
    img.save(target,optimize=True)
    print(target,target.stat().st_size)
