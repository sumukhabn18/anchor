"""Add stage-gated flowing water highlights to a v34 Sakura GLB. No external assets.
Usage: python enhance_sakura_motion_v35.py original.glb output.glb
"""
from pathlib import Path
import sys, math
import numpy as np
from build_world_districts import Master, Geometry, bank, ground


def enhance(source, out):
    m=Master(source)
    if any(n.get('name','').startswith('V35 water') for n in m.nodes):
        raise ValueError('Already enhanced; use the original v34 asset')
    mat='water_glint'
    m.materials[mat]=len(m.doc['materials'])
    m.doc['materials'].append(dict(name='sakura_water_glint',doubleSided=True,alphaMode='BLEND',
        pbrMetallicRoughness=dict(baseColorFactor=[.19,.65,.72,.44],metallicFactor=0,roughnessFactor=.72),emissiveFactor=[.055,.13,.15]))
    a=m.doc['animations'][0]
    def motion(g,stage,name,offset):
        idx=m.add(g,stage,'V35 water '+name,.05)
        times=m.data([[0],[2],[4],[6],[8]],'SCALAR')
        values=m.data([np.array(offset)*v for v in (0,.56,1,.47,0)],'VEC3')
        sm=len(a['samplers']);a['samplers'].append(dict(input=times,output=values,interpolation='LINEAR'))
        a['channels'].append(dict(sampler=sm,target=dict(node=idx,path='translation')))
    # Keep streaks near the center of the bank so their animation does not cross dry land.
    for lane in range(3):
        g=Geometry();offset=(lane-1)*.72
        for i in range(15):
            y=-14.5+i*1.77+lane*.37;x=bank(y)+offset
            g.face(mat,(x-.09,y,-.215),(x+.10,y,-.215),(x+.065,y+.64,-.215),(x-.045,y+.87,-.215))
        motion(g,0,'stream current '+str(lane+1),(.006*math.cos(lane),-.035-.003*lane,0))
    # Waterfall geometry follows the existing waterfall on district 2.
    g=Geometry()
    for i in range(7):
        x=-13.8+i*.47;top=ground(x,8)+.15
        for t in (.15,.44,.72):
            def point(q,dx):return (x+dx,8-5*q-.035,top+(-.18-top)*q+.045)
            g.face(mat,point(t,-.045),point(t,.06),point(t+.12,.06),point(t+.12,-.045))
    motion(g,2,'waterfall sheen',(0,-.014,-.012))
    m.save(out)

if __name__=='__main__':enhance(Path(sys.argv[1]),Path(sys.argv[2]))
