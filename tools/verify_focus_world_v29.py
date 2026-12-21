#!/usr/bin/env python3
"""Static contract checks for v29 changes; run actual Android device tests separately."""
from pathlib import Path
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1]
src=root/'app/src/main/java/com/anchor/focus'
focus=(src/'FocusGuardService.java').read_text(encoding='utf-8')
world=(src/'RealmFilamentView.java').read_text(encoding='utf-8')
activity=(src/'LivingWorldActivity.java').read_text(encoding='utf-8')
manifest=(root/'app/src/main/AndroidManifest.xml').read_text(encoding='utf-8')
gradle=(root/'app/build.gradle').read_text(encoding='utf-8')
checks={
 'Version increment and same package':"versionCode 47" in gradle and "applicationId 'com.anchor.focus'" in gradle,
 'No Accessibility': 'BIND_ACCESSIBILITY_SERVICE' not in manifest,
 'Usage Access required': 'PACKAGE_USAGE_STATS' in manifest,
 'Protected UPI packages': 'FocusGuardPolicy.protectedPackage(pkg)' in focus,
 'Small bottom focus message': '"You\'re in Focus mode"' in focus and 'Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL' in focus,
 'Focus warning duration is at least 5 seconds': 'NOTICE_DURATION_MS = 10000L' in focus and 'postDelayed(scheduledReturnHome' in focus,
 'Touch shield': 'MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT' in focus and 'setOnTouchListener((view, event) -> true)' in focus,
 'Home intent': 'Intent.CATEGORY_HOME' in focus,
 'Payment quick pause': 'Pause for payment' in focus,
 'Layout-aware start': 'initAfterLayout' in world and 'getWidth()<2' in world,
 'Explicit OpenGL backend': 'Engine.Backend.OPENGL' in world,
 'GLB accepted check': 'viewer.getAsset()==null' in world,
 'Model frame reset': 'viewer.resetToDefaultState()' in world,
 'Ready callback controls native fallback': 'realmScene.setReadyListener' in activity,
 'No misleading Filament toast': 'Toast.makeText(this,message,Toast.LENGTH_LONG)' not in activity,
 'No change to Essence': 'RealmGameStore.balance' in activity,
 'Manifest parses': ET.fromstring(manifest) is not None,
}
for name,ok in checks.items():print(('PASS ' if ok else 'FAIL ')+name)
if not all(checks.values()):raise SystemExit('v29 static validation failed')
print('PASS: v29 source contracts (not a phone test)')
