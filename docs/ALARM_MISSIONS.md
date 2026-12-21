# Wake-up alarms — real functionality and risks

Each alarm has a label, time, repeat weekdays, one of nine missions, up to 20 questions, four difficulty levels, six custom tones or the system ringtone, snooze interval and cap, gentle volume ramp, and optional 3/5/10-minute wake check.

| Mission | What happens | Additional needs |
|---|---|---|
| Math | Random arithmetic by difficulty | None |
| Colours | Type the font ink colour, not its written colour name (Stroop) | Colour distinction required; emergency override always available |
| Memory | Memorize an onscreen digit sequence and enter it later | None |
| Typing | Type the displayed phrase accurately | Keyboard |
| Shake | Move the phone; motion sensor counts deliberate shocks | Accelerometer; can be physically inconvenient |
| Steps | Step detector counts steps towards a goal | Compatible step sensor; physical activity permission on Android 10+ |
| Squat movement (experimental) | Approximate accelerometer movement-cycle counts | Accelerometer; not accurate squat verification |
| QR/Barcode | Scan the same saved code; stored fingerprint is SHA-256 | Google Play services Code Scanner; may download a scanner module on first use |
| Photo matching (experimental) | Compare a new camera thumbnail with the original scene's local 64-bit perceptual fingerprint | Camera app; lighting and angle can cause false negatives |

Photo image data is not saved. QR data itself is not saved: only a SHA-256 hash is saved.

Camera/sensor-based missions expose an explicit **Switch to Math** fallback. Emergency long-press dismiss is always available. Do not promise that the app is impossible to bypass, that a movement accurately proves a squat, or that it will always ring on every heavily customized Android firmware.

**Validation on physical phones required:** Alarm sound with screen locked, Android full-screen intent permissions, exact scheduling, reboot, muted audio, camera cancellation, scene mismatch, scanner absence/offline conditions, denied physical-activity permission, snooze cap, and follow-up notification delivery.
