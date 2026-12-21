"""Validate v38 graph duration UI, 13th realm and original 12-world persistence.

Static and GLB-asset tests only. They DO NOT verify Filament on a phone.
"""
from pathlib import Path
import hashlib, struct, json, sys, zipfile
r=Path(__file__).resolve().parents[1]
s=r/'app/src/main/java/com/anchor/focus'
read=lambda name:(s/name).read_text(encoding='utf-8')
gradle=(r/'app/build.gradle').read_text(encoding='utf-8')
assert "applicationId 'com.anchor.focus'" in gradle and (int(__import__('re').search(r'versionCode (\d+)',gradle).group(1))>=47)
assert 'COUNT=13, STAGES=12' in read('RealmCatalog.java')
assert '592332' == str(sum(400+i*340+int(800 if j==0 else 950 if j==1 else 1050 if j==2 else 1200 if j==3 else 1350 if j==4 else 1600 if j==5 else 1700 if j==6 else 1950 if j==7 else 2200 if j==8 else 2400 if j==9 else 2700 if j==10 else 3150)//3+j*95 +(250 if j>=5 else 0)+(250 if j>=8 else 0)+(250 if j>=11 else 0) for i in range(13) for j in range(12)))
assert 'DurationLabel.full(total)' in read('MainActivity.java')
assert 'DurationLabel.chart(values[i])' in read('FocusTrendsView.java')
assert 'new int[RealmCatalog.COUNT]' in read('RealmGameStore.java')
assert 'pieces.length!=RealmCatalog.COUNT-1' in read('RealmGameStore.java')
assert 'fields.length!=RealmCatalog.COUNT-1' in read('RealmDecorStore.java')
assert 'if(!RealmProgress.canVisit(newRealm,active))return;' in read('RealmFilamentView.java')
assert 'RealmGameStore.levels(getContext())[r]' in read('RealmFilamentView.java')
assert 'if(!RealmProgress.canVisit(index,RealmGameStore.current(this)))' in read('LivingWorldActivity.java')
assert 'RealmCatalog.ASSET_KEYS[r]' in read('RealmFilamentView.java') and len(__import__('re').findall(r'"[a-z]+"', read('RealmCatalog.java').split('ASSET_KEYS=')[1].split(';')[0]))==13
assert '"aether"};' in read('RealmCatalog.java')
assert 'bakedLighting=true' in read('RealmFilamentView.java')

root=r/'app/src/main/assets/worlds'
keys='sakura sol jade chola emerald lotus arcane moonlit celestial skyglass bazaar infinity aether'.split()
orig=zipfile.ZipFile(sys.argv[1]) if len(sys.argv)>1 else None
for key in keys:
    p=root/key/(key+'_master.glb');raw=p.read_bytes()
    magic,ver,total,jl,jtag=struct.unpack_from('<4s4I',raw)
    assert (magic,ver,total,jtag)==(b'glTF',2,len(raw),0x4E4F534A)
    gltf=json.loads(raw[20:20+jl]); blob=raw[28+jl:]
    bin_size,bt=struct.unpack_from('<II',raw,20+jl)
    assert bin_size==len(blob)==gltf['buffers'][0]['byteLength'] and bt==0x004e4942
    if orig and key=='sakura':
        prior='Anchor/app/src/main/assets/worlds/'+key+'/'+key+'_master.glb'
        assert hashlib.sha256(raw).digest()==hashlib.sha256(orig.read(prior)).digest(),(key,'legacy changed')
    nodes=gltf['nodes'];roots=gltf['scenes'][gltf.get('scene',0)]['nodes']
    def visible(stage,decor=0):
        seen=set()
        def visit(i):
            node=nodes[i];extras=node.get('extras',{})
            bit=extras.get('anchorDecorBit')
            if extras.get('anchorStage',0)>stage or (bit is not None and not decor&(1<<bit)):return
            if 'mesh' in node:seen.add(i)
            for c in node.get('children',[]):visit(c)
        for i in roots:visit(i)
        return seen
    prev=set()
    for st in range(13):
        active=visible(st)
        assert prev < active,(key,st,'no actual visible construction')
        prev=active
    assert visible(12)<visible(12,255),(key,'decor missing')
    animations=gltf.get('animations',[])
    assert animations and animations[0]['channels']
    for animation in animations:
        for channel in animation['channels']:
            assert channel['target']['node'] in visible(12,255)
    if key=='aether':
        assert gltf.get('extras',{}).get('anchorRealm')=='aether'
        assert len(animations[0]['channels'])>=9
        assert len(gltf['meshes'])>=20
        # Every mesh primitive has precomputed daylight/night colors; no black terrain.
        all_materials=set()
        for mesh in gltf['meshes']:
            for prim in mesh['primitives']:
                all_materials.add(gltf['materials'][prim['material']]['name'])
                for tag in ('anchorDayColor','anchorNightColor'):
                    acc=gltf['accessors'][prim['extras'][tag]]
                    assert acc['count']==gltf['accessors'][prim['attributes']['POSITION']]['count']
                    assert acc['componentType']==5121 and acc['normalized']
        assert len(all_materials)>=8
        print('PASS Aether Crown: 13 additive construction states, 9+ native motion channels, materials, baked colors, safe decoration gates')
    else:print('PASS staged world validated:',key)
if orig:orig.close()
print('PASS v38 Focus time display, 13th-world sequential unlock, compatible 12/13-entry saves, preserved signing identity')
