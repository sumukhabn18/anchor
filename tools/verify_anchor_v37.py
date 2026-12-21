"""Release-specific spoiler and additive geometry checks. No phone/GPU claims."""
from pathlib import Path
import json,struct,hashlib,sys,zipfile
r=Path(__file__).resolve().parents[1];s=r/'app/src/main/java/com/anchor/focus'
ui=(s/'LivingWorldActivity.java').read_text(encoding='utf-8');renderer=(s/'RealmFilamentView.java').read_text(encoding='utf-8')
progress=(s/'RealmProgress.java').read_text(encoding='utf-8')
assert 'previewStage' not in ui and 'districtPreview' not in ui and 'Preview Infinity' not in ui
assert 'if(!RealmProgress.canVisit(index,RealmGameStore.current(this)))' in ui
assert 'if(!RealmProgress.canVisit(realm,active))return;' in ui
assert 'if(!RealmProgress.canVisit(newRealm,active))return;' in renderer
assert 'RealmGameStore.levels(getContext())[r]' in renderer
assert 'storedStage=RealmGameStore.levels(this)[realm]' in ui
assert 'throw new IllegalArgumentException("Realm is locked")' in progress
assert 'RealmProgress.canVisit(i,RealmGameStore.current(this))?' in ui
assert 'bakedLighting=true' in renderer and 'GlbStageFilter.filter(raw,st,mask,baked,dark' in renderer
assert '.orbitHomePosition(1.95f,2.65f,-0.75f)' in renderer
assert (int(__import__('re').search(r'versionCode (\d+)',(r/'app/build.gradle').read_text()).group(1))>=47)
print('PASS spoiler barriers in list, settings, journal, activity and Filament; closer camera; safe baked renderer')

def parse(raw):
    n=struct.unpack_from('<I',raw,12)[0];return json.loads(raw[20:20+n]),raw[28+n:]
# v42 replaces the other 12 assets; verify their new contracts in verify_anchor_v42.py.
keys=['sakura']
sigs=set();added=0
old_zip=zipfile.ZipFile(sys.argv[1]) if len(sys.argv)>1 else None
for key in keys:
    path=r/'app/src/main/assets/worlds'/key/(key+'_master.glb')
    doc,blob=parse(path.read_bytes());assert doc['extras']['anchorJourneyVersion']==37
    nodes=[n for n in doc['nodes'] if n.get('name','').startswith('V37 ')]
    assert sorted(n['extras']['anchorStage'] for n in nodes)==([0,3,8] if key=='sakura' else [6])
    h=hashlib.sha256()
    for n in nodes:
        assert 'mesh' in n
        for p in doc['meshes'][n['mesh']]['primitives']:
            pa=doc['accessors'][p['attributes']['POSITION']];pv=doc['bufferViews'][pa['bufferView']];o=pv.get('byteOffset',0)
            h.update(blob[o:o+pv['byteLength']]);added+=pa['count']
            assert all(doc['accessors'][p['extras'][kind]]['count']==pa['count'] for kind in ('anchorDayColor','anchorNightColor'))
    assert h.digest() not in sigs;sigs.add(h.digest())
    if old_zip:
        old,old_blob=parse(old_zip.read('Anchor/'+path.relative_to(r).as_posix()))
        # Original binaries (including baked colors), material definitions, stages and animation data are retained byte-for-byte.
        assert blob.startswith(old_blob)
        assert doc['meshes'][:len(old['meshes'])]==old['meshes']
        assert doc['materials']==old['materials'] and doc['animations']==old['animations']
        assert doc['accessors'][:len(old['accessors'])]==old['accessors']
        assert doc['bufferViews'][:len(old['bufferViews'])]==old['bufferViews']
    if key=='sakura':
        terrace=nodes[-1];assert terrace['extras']['anchorStage']==8
        pts=[doc['accessors'][p['attributes']['POSITION']] for p in doc['meshes'][terrace['mesh']]['primitives']]
        assert max(a['max'][0] for a in pts)>28.0  # original terrain radius ~22.0
    print('PASS',key, len(nodes),'new staged scenery mesh group(s)')
if old_zip:old_zip.close()
print(f'PASS {len(sigs)} unique detail sets, {added:,} new shaded vertices; original v36 payload '+('verified unchanged' if old_zip else 'not compared'))
