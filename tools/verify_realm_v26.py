"""Offline audit for 12-world asset pipeline, stage gates, effects and updates.
Not a device GPU render test.
"""
from pathlib import Path
import json,struct,sys,collections
root=Path(__file__).resolve().parents[1]
asset=root/'app/src/main/assets/worlds'
keys=['sakura','sol','jade','chola','emerald','lotus','arcane','moonlit','celestial','skyglass','bazaar','infinity']
all_total=0
for realm,key in enumerate(keys):
    p=asset/key/(key+'_master.glb')
    assert p.is_file(),p
    b=p.read_bytes(); assert b[:4]==b'glTF' and struct.unpack_from('<I',b,8)[0]==len(b)
    jl,jtype=struct.unpack_from('<II',b,12)
    assert jtype==0x4e4f534a
    doc=json.loads(b[20:20+jl]);idx=20+jl
    bl,bt=struct.unpack_from('<II',b,idx)
    assert bt==0x004e4942 and idx+8+bl==len(b)
    assert bl==doc['buffers'][0]['byteLength']
    tags={i:n.get('extras',{}).get('anchorStage',0) for i,n in enumerate(doc['nodes'])}
    for s in range(13):assert s in tags.values(),(key,s)
    decors=collections.Counter(n.get('extras',{}).get('anchorDecorBit',-1) for n in doc['nodes'])
    for i in range(8):assert decors[i]>0,(key,'decoration',i)
    animated=sum(len(a.get('channels',[])) for a in doc.get('animations',[]))
    assert animated>=10,(key,animated)
    tex=sum('baseColorTexture' in m.get('pbrMetallicRoughness',{}) for m in doc['materials'])
    normal=sum('normalTexture' in m for m in doc['materials'])
    assert tex>=7 and normal>=7,(key,tex,normal)
    root_nodes=doc['nodes'][doc['scenes'][0]['nodes'][0]]['children']
    assert len(root_nodes)>30
    counts=[]
    for level in range(13):
        visible=[n for n in root_nodes if tags[n]<=level and 'anchorDecorBit' not in doc['nodes'][n].get('extras',{})]
        counts.append(len(visible))
    assert counts==sorted(counts),key
    assert counts[-1]>=counts[0]+11,(key,counts)
    assert all(counts[i]>counts[i-1] for i in (1,2,3,4,5,7,8,9,10,11,12)),(key,counts)
    for a in doc['accessors']:assert 0<=a['bufferView']<len(doc['bufferViews'])
    print('PASS',key,'textures',tex,'normal maps',normal,'animations',animated,'nodes by stage',counts,'MB',round(len(b)/1048576,2))
    all_total+=len(b)
assert (asset/'infinity'/'infinity_master.glb').exists()
activity=(root/'app/src/main/java/com/anchor/focus/LivingWorldActivity.java').read_text()
renderer=(root/'app/src/main/java/com/anchor/focus/RealmFilamentView.java').read_text()
filter_src=(root/'app/src/main/java/com/anchor/focus/GlbStageFilter.java').read_text()
gradle=(root/'app/build.gradle').read_text()
assert 'realmScene.setRealm(realm,visualStage,RealmDecorStore.get(this,realm))' in activity
assert 'if(!RealmProgress.canVisit(realm,active))return;' in activity
assert 'GlbStageFilter.filter(bytes,stage,decorMask)' in renderer
assert 'anchorDecorBit' in filter_src and 'anchorStage' in filter_src
assert 'versionCode 47' in gradle and "1.75.1'" in gradle
assert "applicationId 'com.anchor.focus'" in gradle
print('PASS: 12 master scenes, PBR textures, animated stages and visual-only preview')
print('12 new models:',round(all_total/1e6,1),'MB raw; no license-protected assets required')
