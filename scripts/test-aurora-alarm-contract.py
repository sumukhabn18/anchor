"""Focused source-level contract checks for the two user-reported regressions.
These cannot replace an on-device alarm test or a full Android build.
"""
from pathlib import Path
r=Path(__file__).resolve().parents[1]
src=r/'app/src/main/java/com/anchor/focus'

def text(file):return (src/file).read_text(encoding='utf-8')
checks={
    'Full-screen alarm notification': '.setFullScreenIntent(p, true)' in text('WakeAlarmService.java'),
    'Alarm routed to challenge activity': 'new Intent(c, WakeRingingActivity.class)' in text('WakeAlarmService.java'),
    'Ring identity retained for app relaunch': '"active_id"' in text('WakeAlarmService.java') and '"active_label"' in text('WakeAlarmService.java'),
    'App foreground resumes active challenge': 'WakeAlarmService.challengeIntent(a)' in text('AnchorApplication.java'),
    'No app PIN; wake challenge retained': 'PinGateActivity' not in text('AnchorApplication.java') and 'if(a instanceof WakeRingingActivity)return;' in text('AnchorApplication.java'),
    'Alarm notice has challenge action': '"OPEN CHALLENGE"' in text('WakeAlarmService.java'),
    'Alarm page has no bypass stop': 'STOP RINGING ALARM' not in text('MainActivity.java') and 'STOP RINGING ALARM' not in text('WakeAlarmsActivity.java'),
    'Alarm widget opens challenge': '"SOLVE →"' in text('AlarmWidget.java') and 'WakeAlarmService.challengeIntent(c)' in text('AlarmWidget.java'),
    'Ringing screen no stop control': 'STOP ALARM (EMERGENCY)' not in text('WakeRingingActivity.java') and 'stopTop=' not in text('WakeRingingActivity.java'),
    'Ringing screen cannot be backed out': 'getOnBackInvokedDispatcher()' in text('WakeRingingActivity.java'),
    'Unusable missions can fall back to math': 'fallbackToMath(' in text('WakeRingingActivity.java'),
    'Audio safety timeout retained': 'handler.postDelayed(timeout, 5L * 60L * 1000L)' in text('WakeAlarmService.java'),
    'Main ambient motion continuously redraws': 'postInvalidateDelayed(AnchorMotion.frameDelay(getContext(),42))' in text('AmbientMotionView.java'),
    'Four home tiles use real-time kinetic effects': 'new MotionTileView(this,target)' in text('MainActivity.java'),
    'Focus widget uses launcher-hosted motion': 'setProgressBar(R.id.focus_widget_progress,totalSec,doneSec,!paused)' in text('FocusWidget.java'),
    'Version code increments over previous realms update': 'versionCode 47' in (r/'app/build.gradle').read_text(),
    'Application ID preserved': "applicationId 'com.anchor.focus'" in (r/'app/build.gradle').read_text(),
    'Lockscreen activity configured': 'android:showWhenLocked="true"' in (r/'app/src/main/AndroidManifest.xml').read_text(),
}
for name,okay in checks.items():
    print(('PASS' if okay else 'FAIL')+'  '+name)
if not all(checks.values()):raise SystemExit('Alarm/motion regression check FAILED')
print('PASS: %d targeted static checks'%len(checks))
