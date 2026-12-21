"""Check the reachable geometry, gating, embedded resources and animation of every v34 master."""
from pathlib import Path
import hashlib
import json
import struct

root = Path(__file__).resolve().parents[1]
worlds = root/'app/src/main/assets/worlds'
keys = 'sakura sol jade chola emerald lotus arcane moonlit celestial skyglass bazaar infinity aether'.split()
signatures = set()
for key in keys:
    raw = (worlds/key/f'{key}_master.glb').read_bytes()
    magic, version, size, jl, jt = struct.unpack_from('<4s4I', raw)
    assert (magic, version, size, jt) == (b'glTF', 2, len(raw), 0x4E4F534A)
    d = json.loads(raw[20:20+jl])
    bl, bt = struct.unpack_from('<II', raw, 20+jl)
    blob = memoryview(raw)[28+jl:]
    assert len(blob) == bl == d['buffers'][0]['byteLength'] and bt == 0x004E4942
    for v in d['bufferViews']:
        assert v['buffer'] == 0 and v.get('byteOffset',0)+v['byteLength'] <= bl
    for image in d['images']:
        v = d['bufferViews'][image['bufferView']]
        start = v.get('byteOffset',0)
        assert blob[start:start+2].tobytes() in (b'\xff\xd8', b'\x89P')
    for mat in d['materials']:
        if 'baseColorTexture' not in mat['pbrMetallicRoughness']:continue
        tex = mat['pbrMetallicRoughness']['baseColorTexture']['index']
        assert 0 <= d['textures'][tex]['source'] < len(d['images'])
    def geom(stage, mask=0):
        seen=set()
        def visit(i):
            node=d['nodes'][i]
            tag=node.get('extras',{})
            bit=tag.get('anchorDecorBit')
            if tag.get('anchorStage',0)>stage or (bit is not None and (1<<bit)&mask==0):
                return
            if 'mesh' in node:seen.add(i)
            for child in node.get('children',[]):visit(child)
        for i in d['scenes'][d.get('scene',0)]['nodes']:visit(i)
        return seen
    prev=set()
    for stage in range(13):
        visible=geom(stage)
        assert prev < visible,(key,stage)
        prev=visible
    for bit in range(8):
        assert geom(3,1<<bit)==geom(3)
        assert geom(12) < geom(12,1<<bit)
    assert d.get('animations') and all(a['channels'] for a in d['animations'])
    for a in d['animations']:
        for c in a['channels']:
            assert c['target']['node'] in geom(12,255)
    sig=hashlib.sha256()
    for i in sorted(geom(12)-geom(11)):
        for p in d['meshes'][d['nodes'][i]['mesh']]['primitives']:
            ac=d['accessors'][p['attributes']['POSITION']]
            v=d['bufferViews'][ac['bufferView']]
            start=v.get('byteOffset',0);sig.update(blob[start:start+v['byteLength']])
    assert sig.digest() not in signatures
    signatures.add(sig.digest())
    for mesh in d['meshes']:
        for p in mesh['primitives']:
            a=p['attributes']
            assert {'NORMAL','POSITION','TEXCOORD_0'} <= a.keys()
            assert len({d['accessors'][a[k]]['count'] for k in ('NORMAL','POSITION','TEXCOORD_0')})==1
    print(f'PASS {key}: 13 increasing geometry states, 8 decoration gates, unique final geometry')
