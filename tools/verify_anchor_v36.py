"""Standard-library asset and integration checks for the portable color mode."""
import json, struct, statistics
from pathlib import Path
r=Path(__file__).resolve().parents[1];src=r/'app/src/main/java/com/anchor/focus'
read=lambda n:(src/n).read_text(encoding='utf-8')
filter=read('GlbStageFilter.java');view=read('RealmFilamentView.java');ui=read('LivingWorldActivity.java')
assert (int(__import__('re').search(r'versionCode (\d+)',(r/'app/build.gradle').read_text()).group(1))>=47)
assert 'applicationId \'com.anchor.focus\'' in (r/'app/build.gradle').read_text()
assert 'if(baked)applyBakedLighting(document,night)' in filter
assert 'attributes.put("COLOR_0",color)' in filter
assert 'KHR_materials_unlit' in filter and 'document.remove("textures")' in filter and 'document.remove("images")' in filter
assert 'bakedLighting=true' in view and 'GlbStageFilter.filter(raw,st,mask,baked,dark' in view
assert 'getBoolean("bakedLightingV36",true)' in ui and 'setBakedLighting(bakedLighting)' in ui
assert 'RealmProgress.visualStage' in ui and 'districtPreview()' not in ui
worlds=r/'app/src/main/assets/worlds'
keys='sakura sol jade chola emerald lotus arcane moonlit celestial skyglass bazaar infinity'.split()
vertices=0; primitives=0
for key in keys:
    b=(worlds/key/(key+'_master.glb')).read_bytes();jl=struct.unpack_from('<I',b,12)[0];d=json.loads(b[20:20+jl]);blob=memoryview(b)[28+jl:]
    assert d['extras']['anchorBakedLightingVersion']==36
    assert d['images'] and d['textures']
    daytime=[];moonlight=[]
    for m in d['meshes']:
        for p in m['primitives']:
            n=d['accessors'][p['attributes']['POSITION']]['count'];vertices+=n;primitives+=1
            assert 'COLOR_0' not in p['attributes'] # original PBR stays neutral
            for tag,means in [('anchorDayColor',daytime),('anchorNightColor',moonlight)]:
                a=d['accessors'][p['extras'][tag]];assert a['count']==n and a['normalized'] and a['componentType']==5121 and a['type']=='VEC4'
                v=d['bufferViews'][a['bufferView']];o=v.get('byteOffset',0)
                assert o%4==0 and v['byteLength']==n*4 and o+n*4<=len(blob)
                data=blob[o:o+n*4].tobytes();assert set(data[3::4])=={255}
                assert min(data[0::4])>=2 and min(data[1::4])>=2 and min(data[2::4])>=2
                mean=(sum(data[0::4])*.2126+sum(data[1::4])*.7152+sum(data[2::4])*.0722)/(255*n)
                assert mean>.012,(key,m['name'],mean)
                means.append(mean)
            assert p['extras']['anchorDayColor']!=p['extras']['anchorNightColor']
    assert statistics.mean(daytime)>.07 and statistics.mean(moonlight)>.04
    print(f'PASS {key}: valid colors, mean linear luminance {statistics.mean(daytime):.3f} / {statistics.mean(moonlight):.3f}')
print(f'PASS {primitives} primitives, {vertices:,} colored vertices; preserved PBR, default baked mode and settings source checks')
