from pathlib import Path
import xml.etree.ElementTree as ET
r=Path(__file__).resolve().parents[1]
s=r/'app/src/main/java/com/anchor/focus'
read=lambda n:(s/n).read_text(encoding='utf-8')
gradle=(r/'app/build.gradle').read_text(encoding='utf-8')
manifest=(r/'app/src/main/AndroidManifest.xml').read_text(encoding='utf-8')
checks={
 'v32 version and stable app ID': (int(__import__('re').search(r'versionCode (\d+)',gradle).group(1))>=47) and "applicationId 'com.anchor.focus'" in gradle,
 'longer Focus warning': 'NOTICE_DURATION_MS = 12000L' in read('FocusGuardService.java'),
 'Focus warning survives on launcher': 'showHomeNotice()' in read('FocusGuardService.java'),
 'home warning removed on other apps': 'clearHomeNotice()' in read('FocusGuardService.java'),
 'Mindful Pause opt-in': 'getBoolean("enabled",false)' in read('MindfulPause.java'),
 'Mindful delay 15/20/30': all(f'seconds=={x}' in read('MindfulPause.java') for x in (15,20,30)),
 'separate Mindful selected packages': '"anchor_mindful_pause_v32"' in read('MindfulPause.java'),
 'full hourglass animation': 'postInvalidateDelayed(AnchorMotion.frameDelay' in read('BreathHourglassView.java'),
 'outside-focus service monitoring': 'MindfulPause.shouldPause' in read('FocusGuardService.java'),
 'no Accessibility service': 'BIND_ACCESSIBILITY_SERVICE' not in manifest and '.FocusAccessibilityService' not in manifest,
 'protected payment apps': all(pkg in read('FocusGuardPolicy.java') for pkg in ['com.google.android.apps.nbu.paisa.user','com.phonepe.app','net.one97.paytm','in.org.npci.upiapp']),
 'Pomodoro uses Focus timer': 'TaskStore.startFocus(this,p.focus)' in read('PomodoroActivity.java'),
 'Pomodoro can customize times': 'NumberPicker' in read('PomodoroActivity.java'),
 'Pomodoro break has no credits': 'putInt("stage",BREAK)' in read('PomodoroActivity.java'),
 'Sound Studio white/pink/brown noise generated live': 'PINK = 1, BROWN = 2' in read('NoiseEngine.java'),  # v47: replaced the unused six-track SoundscapeSynth
 'Background sound service': '.AnchorSoundMixService' in manifest and 'foregroundServiceType="mediaPlayback"' in manifest,
 'Sound Studio has mixing sliders': 'new SeekBar(this)' in read('AnchorSoundStudioActivity.java'),
 'Focus links both new studios': 'new Intent(this,AnchorSoundStudioActivity.class)' in read('MainActivity.java') and 'new Intent(this,PomodoroActivity.class)' in read('MainActivity.java'),
 'Existing alarm and world remain': all((s/x).exists() for x in ['WakeAlarmService.java','RealmFilamentView.java','RealmGameStore.java']),
 'No new app PIN': 'PinGateActivity' not in manifest,
}
for n,ok in checks.items():print(('PASS' if ok else 'FAIL'),n)
if not all(checks.values()):raise SystemExit('Anchor v32 regression failure')
for f in (r/'app/src/main').rglob('*.xml'):ET.parse(f)
print(f'PASS {len(checks)} v32 contracts + Android XML syntax')
