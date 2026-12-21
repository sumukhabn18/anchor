# Widgets and motion — Anchor 18

Anchor's in-app UI uses a local animated aurora-and-particle background and gently animated transitions, with reduced-motion/power-saver handling. The 3D Living World uses the existing OpenGL view and progression engine.

Android home widgets **do not support a constantly running OpenGL or 60 fps animation**. The widgets therefore prioritize live data, safe interactions and battery life. Task and Alarm widgets use collection views that can scroll through all current items; Focus uses a native Chronometer to display a countdown during active sessions; Timer is separate. Tap actions use PendingIntents to open/edit/toggle. Alarm widget changes its action to STOP while ringing.

Widget layout depends on launcher grid sizing. Resizing may trigger a compact variant. Not all launchers render gradients or text with pixel-identical appearance. Test on Pixel Launcher, One UI and other intended launchers before a public release.


Anchor 18 adds distinct aurora-themed XML gradients to Tasks, Focus and Alarms and a native next-alarm Chronometer. These are GPU-light, widget-host-compatible state changes, not fake GIF rendering.
