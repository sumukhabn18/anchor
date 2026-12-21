"""Release-specific source and asset checks; not Android runtime tests."""
from pathlib import Path
import json,struct
r=Path(__file__).resolve().parents[1];s=r/'app/src/main/java/com/anchor/focus';read=lambda n:(s/n).read_text(encoding='utf-8')
ui=read('LivingWorldActivity.java');mix=read('AnchorSoundMixService.java');audio=read('AnchorSoundStudioActivity.java');stage=read('GlbStageFilter.java')
checks={
 'v35 and preserved identity':(int(__import__('re').search(r'versionCode (\d+)',(r/'app/build.gradle').read_text()).group(1))>=47) and "applicationId 'com.anchor.focus'" in (r/'app/build.gradle').read_text(),
 'future realm cannot spend': 'if(selectedRealm>active)' in ui,
 'locked realm cannot edit decorations': 'if(!RealmProgress.canVisit(selectedRealm,RealmGameStore.current(this)))return;' in ui,
 'purchased district display only': 'RealmProgress.visualStage' in ui and 'districtPreview()' not in ui,
 'settings stored': 'putInt("lightMode",lightMode)' in ui and 'putBoolean("reducedMotion",reducedMotion)' in ui,
 'journal uses remaining earned credit': 'RealmProgress.remainingEssence(levels,wallet)' in ui,
 'sleep timer retained on mix changes': 'if(!active)deadline=SoundMixRules.deadline' in mix,
 'sound focus denied stops playback': 'if(!hasFocus){stopSelf();' in mix,
 'muted tracks released': 'if(amounts[i]==0){release(i);continue;}' in mix,
 'sleep fade applied': 'SoundMixRules.fade' in mix,
 'stop preserves mix': 'stop.setOnClickListener(v->{AnchorSoundMixService.stop(this)' in audio,
 'live animation channels gated': 'if(!reachable.contains(target))continue;' in stage,
 'wrapper present': all((r/p).is_file() for p in ('gradlew.bat','gradle/wrapper/gradle-wrapper.jar','gradle/wrapper/gradle-wrapper.properties')),
}
for n,passed in checks.items():print(('PASS' if passed else 'FAIL'),n)
assert all(checks.values())
for key,expected in {'sakura':{0:3,2:1}}.items():
    b=(r/'app/src/main/assets/worlds'/key/(key+'_master.glb')).read_bytes();d=json.loads(b[20:20+struct.unpack_from('<I',b,12)[0]])
    targets={c['target']['node'] for a in d['animations'] for c in a['channels']};found={}
    for i,node in enumerate(d['nodes']):
        if node.get('name','').startswith(('V35 water','V35 regional')):
            assert i in targets and 'mesh' in node
            st=node['extras']['anchorStage'];found[st]=found.get(st,0)+1
    assert found==expected,(key,found,expected)
    print('PASS',key,'new stage-gated animation targets',found)
