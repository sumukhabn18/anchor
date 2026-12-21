# Anchor Cities v23 — engineering release notes

**Not a signed APK.** This source package retains `applicationId com.anchor.focus` and uses Android internal versionCode 23. Only the original keystore can sign an update accepted by an existing Anchor installation.

## Scope implemented

- **12 linked fantasy realms, 12 construction stages each (144 permanent upgrades)**. Japan, Mexican-inspired sun-city, Chinese-inspired jade mountains, South Indian-inspired temple city, Emerald Ziggurat jungle, Lotus City, Arcane Academy, Moonlit Labyrinth, Celestial Citadels, Skyglass Metropolis, Astral Bazaar and Infinity Castle. Each completed world unlocks the next.
- Cost model: **10 Essence per eligible completed minute = 600 Essence/hour**. Upgrade price = `400 + realmIndex*340 + floor(AREA_GAIN[stage]/3) + stage*95 + cumulative landmark-tier premium`. Each district has a virtual construction-area gain; the numbers model development work, not literal real-world surveyed square metres. Cost rises with land size, later tiers and architectural complexity.
- Entire campaign: **522,288 Essence = 870.48 focus hours**. At 2h/day, approximately 435 days; at 3h/day, approximately 290 days. This is workload, not a promise of a fixed year or a calendar lock.
- **Migration:** V22 8-realm stages/decorations remain archived in their original preferences and backup fields. V23 has a distinct 12-realm purchase ledger starting at stage zero. All historical eligible focus minutes remain in the Essence wallet. Existing V22 source saves can be imported using backup schema 5, with new fields optional. Old scenery and purchases are not rendered in the new main World, but their data remains available in backups.
- **New OpenGL environments:** connected floating districts, elevated bridges, temple skylines, jungle ziggurats, magic academies, sky city towers, astrolight markets, waterfalls, swaying plants, illuminated windows, softly animated camera and scenic skies. Eight removable free decoration types, including fountains, festival banners, observatories and hedges. 30fps redraw target and Reduce Motion option retained.
- Existing Tasks, Focus timer, Focus charts, Reels estimates, alarm challenges and Android widgets are preserved. No app-opening PIN.

## Work completed in the authoring environment

- 756 campaign economy assertions passed, including progression locks, cost monotonicity, cost/area correlation and cumulative spend.
- 636 3D generation assertions passed across all 12 realms x 13 states. Peak mesh count was 289,290 vertices; all positions, colors and normals finite, and geometry never decreases after purchase.
- Legacy tests passed: 20 core, 10 timer, 19 alarm, 1,597 randomized wake challenges, 34 legacy economy, 20 legacy mesh.
- 54 Java files parse without errors, 26 XML resources validate, existing Android source contract and alarm-notification checks pass.

## Unverified: must test on Windows and phone

- Android Gradle compilation and packaging are **not** performed here (no Android SDK/keystore). No signed APK is included.
- OpenGL shader compile/link and frame times require testing on the target phone. Long-session heat, battery and smoothness are not guaranteed; 289k vertices in the final city could be expensive on older devices.
- Real-device image quality is **procedurally stylized**, NOT equivalent to the hyper-detailed concept art uploaded by the user. Matching those cinematic references needs a dedicated professional 3D asset/texture pipeline, lighting, LODs and device QA. No AI concept image has been substituted for gameplay.
- Always test wake alarms both locked and unlocked, widgets, focus blocking, earning ledger, backups and old APK update compatibility before distributing to friends.
