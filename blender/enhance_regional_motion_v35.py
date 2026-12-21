"""Additional unique animated landmark accents for three v34 realms.
Usage: python enhance_regional_motion_v35.py INPUT_WORLDS OUTPUT_WORLDS
All scenes remain GLB and no external textures or game models are used.
"""
import math,sys
from pathlib import Path
from build_world_districts import Master,Geometry

TAU=math.tau

def enhance(source,out,key):
    m=Master(source);a=m.doc['animations'][0]
    if any(n.get('name','').startswith('V35 regional') for n in m.nodes):raise ValueError('Already enhanced')
    color={'lotus':(.32,.73,.69),'skyglass':(.23,.67,.92),'infinity':(.62,.39,.94)}[key]
    mat='regional_glow';m.materials[mat]=len(m.doc['materials']);m.doc['materials'].append(dict(name=key+'_regional_glow',doubleSided=True,
        emissiveFactor=[v*.32 for v in color],pbrMetallicRoughness=dict(baseColorFactor=[*color,1],metallicFactor=0,roughnessFactor=.65)))
    g=Geometry();scale=1/56
    if key=='lotus':
        # Low carved radial ornament around the luminous lotus, above its shallow pool.
        for j in range(12):
            a0=j*TAU/12
            for i in range(9):
                t=a0+(i/9)*.32;u=a0+((i+1)/9)*.32
                g.rod(mat,(12*math.cos(t),12*math.sin(t),0),(12*math.cos(u),12*math.sin(u),0),.09)
        stage=5;origin=(0,4,.6);name='Lotus pool ring';period=32
    elif key=='skyglass':
        # Small luminous fins circling the upper observation deck, rather than reused particles.
        for j in range(6):
            t=j*TAU/6
            g.rod(mat,(3.8*math.cos(t),3.8*math.sin(t),-.12),(3.8*math.cos(t),3.8*math.sin(t),.14),.11)
            g.rod(mat,(3.8*math.cos(t),3.8*math.sin(t),.14),(3.3*math.cos(t),3.3*math.sin(t),.42),.08)
        stage=10;origin=(-4.72,2,15.6);name='Skyglass rotating beacon';period=18
    else:
        # Crown of the final spire, built only at completion.
        for j in range(8):
            t=j*TAU/8;u=t+.27
            g.rod(mat,(3.5*math.cos(t),3.5*math.sin(t),-.28),(3.5*math.cos(u),3.5*math.sin(u),.28),.095)
        stage=12;origin=(0,4,28);name='Infinity crown';period=42
    idx=m.add(g,stage,'V35 regional '+name,scale);m.nodes[idx]['translation']=[v*scale for v in origin]
    period=max(float(m.doc['accessors'][s['input']]['max'][0]) for s in a['samplers']);times=m.data([[period*i/8] for i in range(9)],'SCALAR');values=m.data([[0,0,math.sin(TAU*i/16),math.cos(TAU*i/16)] for i in range(9)],'VEC4')
    s=len(a['samplers']);a['samplers'].append(dict(input=times,output=values,interpolation='LINEAR'));a['channels'].append(dict(sampler=s,target=dict(node=idx,path='rotation')))
    m.save(out)

if __name__=='__main__':
    for k in ('lotus','skyglass','infinity'):
        enhance(Path(sys.argv[1])/k/(k+'_master.glb'),Path(sys.argv[2])/k/(k+'_master.glb'),k)
