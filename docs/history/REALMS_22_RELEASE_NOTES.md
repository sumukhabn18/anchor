# HISTORICAL RELEASE NOTES — V22 ONLY (NOT CURRENT)

This document describes the previous eight-realm prototype. The CURRENT implementation is v23 and is documented in CITIES_23_RELEASE_NOTES.md.

# Anchor Realm Campaign — implementation and verification

## Core design
- Existing Android package ID unchanged: `com.anchor.focus`; versionCode `22`.
- `RealmCatalog`: eight sequential realms × seven upgrades; costs total **210,210 Essence**.
- `RealmGameStore`: atomic stage purchase. Spent currency is derived from paid upgrades, avoiding drifting counters or duplicate debits. Complete realm N before upgrading realm N+1. Credits come only from existing eligible, completed focus minutes at 10 Essence/minute.
- Old world records remain unmodified and old-world spend is *not* deducted in the new campaign, because its playable world has been retired; this is a one-time implicit migration of earned effort, not a deletion of history.
- `RealmDecorStore`: no-cost toggleable decorations. Requires stage 3 in that realm. Remove/customize at any time, even after world completion.
- `TaskStore`: existing JSON backup schema 5 extended with `realmLevels` and `realmDecorations`; backups without these fields still import as zero progress; imported stages are validated against credited minutes.
- `IslandMesh.makeRealm`: eight distinct procedural architecture generators with seven-stage variation, animated water, clouds and flora. Existing legacy `IslandMesh.make` retained for old tests and compatibility.
- `LivingWorldView`: reuses OpenGL ES 2.0 renderer, bounded 30 fps and shader motion; supports per-realm mesh updates. Does not add internet or new permissions.
- Focus graphs: `FocusTrendsView` 950ms bar animation; `UsageReader.screenMinutesBetween` uses Android usage statistics; Instagram/YouTube counts are *estimates*, not actual video views.

## QA done here
- `RealmCampaignTest`: 191 assertions, complete sequential progression without stage skips or repeated purchases.
- `RealmMeshTest`: 136 geometry checks for 64 stages/scenes, finite vertices and bounded geometry sizes.
- Existing Java tests: 20 CoreRules, 10 TimerMath, 19 AlarmRules, 1,597 WakeChallengeDeck, 34 legacy WorldEconomy and 20 IslandMesh checks.
- Java source parser: 54 files; 26 Android XML files valid.
- Existing alarm/motion and release source audits pass after updating expected version code.

**Not performed:** full Android Gradle compile, device rendering or signing (authoring environment lacks Android SDK/keystore); screenshot acceptance and FPS/battery profiling; Android OEM fullscreen-alarm behavior. These must be performed on the owner's phone.

## Visual expectations
These are newly generated *stylized procedural 3D* levels with dynamic effects. They are not photorealistic high-budget assets or an exact reproduction of the uploaded fantasy-city references. Achieving that would require a dedicated 3D asset pipeline (e.g., Blender + commercial/CC0 PBR models, textures, optimized LODs, and engine rendering), plus art direction and on-device QA. No source-only update can honestly guarantee the reference render quality without those assets and tests.
