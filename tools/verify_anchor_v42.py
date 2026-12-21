"""Replacement art contract. Validates real mesh buffers, not just node names."""
from pathlib import Path
import hashlib,struct,json,zipfile,sys,math
r=Path(__file__).resolve().parents[1];root=r/'app/src/main/assets/worlds'
keys='sakura sol jade chola emerald lotus arcane moonlit celestial skyglass bazaar infinity aether'.split()
orig=zipfile.ZipFile(sys.argv[1]) if len(sys.argv)>1 else None
stage_hashes=set();total=0;stages=0;animations=0
for key in keys:
    p=root/key/(key+'_master.glb');raw=p.read_bytes();jl=struct.unpack_from('<I',raw,12)[0];d=json.loads(raw[20:20+jl]);blob=raw[28+jl:];hashes=[]
    if key=='sakura':
        if orig:assert raw==orig.read('Anchor/'+p.relative_to(r).as_posix())
        print('PASS Sakura unchanged' if orig else 'PASS Sakura retained');continue
    assert d['extras']['anchorArtVersion']==42 and d['extras']['anchorRealm']==key and d['extras']['anchorStageSafeShadows']==42
    if orig:assert raw!=orig.read('Anchor/'+p.relative_to(r).as_posix())
    nodes=d['nodes'];district={n['extras']['anchorStage']:n for n in nodes if ' district ' in n.get('name','')};assert set(district)==set(range(13))
    for stage,n in sorted(district.items()):
        h=hashlib.sha256();triangles=0
        for prim in d['meshes'][n['mesh']]['primitives']:
            a=d['accessors'][prim['attributes']['POSITION']];v=d['bufferViews'][a['bufferView']];o=v.get('byteOffset',0);h.update(blob[o:o+v['byteLength']]);total+=a['count'];triangles+=d['accessors'][prim['indices']]['count']//3
            for tag in ('anchorDayColor','anchorNightColor'):
                ac=d['accessors'][prim['extras'][tag]];assert ac['count']==a['count'] and ac['componentType']==5121 and ac['normalized']
        assert triangles>0 and h.digest() not in stage_hashes,(key,stage);stage_hashes.add(h.digest());stages+=1
    assert {n['extras']['anchorDecorBit'] for n in nodes if 'anchorDecorBit' in n.get('extras',{})}==set(range(8))
    channels=d['animations'][0]['channels'];assert len(channels)>=5;animations+=len(channels)
    for c in channels:
        target=nodes[c['target']['node']];assert 'mesh' in target and target['extras']['anchorStage'] in range(13)
        sm=d['animations'][0]['samplers'][c['sampler']];a=d['accessors'][sm['output']];assert a['count']==d['accessors'][sm['input']]['count']
    print(f'PASS {key}: independent 13 structural states, {len(channels)} motion channels, 8 optional decorations')
assert stages==156
src=r/'app/src/main/java/com/anchor/focus';gradle=(r/'app/build.gradle').read_text()
assert (int(__import__('re').search(r'versionCode (\d+)',gradle).group(1))>=47) and "applicationId 'com.anchor.focus'" in gradle
assert 'RealmCatalog.stageName(selectedRealm,level)' in (src/'LivingWorldActivity.java').read_text()
if orig:
    # Only realm catalog/UI and app version may differ in Android code. Renderer, billing and save stores stay identical.
    for p in (r/'app/src').rglob('*'):
        if p.is_file() and p.suffix!='.glb' and p.name not in ('RealmCatalog.java','LivingWorldActivity.java'):
            assert p.read_bytes()==orig.read('Anchor/'+p.relative_to(r).as_posix()),p
    for p in (r/'backend').rglob('*'):
        if p.is_file():assert p.read_bytes()==orig.read('Anchor/'+p.relative_to(r).as_posix()),p
    orig.close()
print(f'PASS {stages} unique structural meshes; {total:,} structural vertices; {animations} new-world motion channels')
