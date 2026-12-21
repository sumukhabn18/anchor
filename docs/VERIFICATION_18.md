# Anchor Studio 18 — Verification boundaries

**Verification date:** 7 November 2026. **Source release candidate, not a production APK.**

Completed offline in the authoring environment:

- Java AST parsing via `javac` helper for **47 Java source files** (syntax only, not Android type checking).
- Android XML/manifest and `R.*` reference checker: **26 valid XML files**, manifest components found.
- Java pure-logic tests: **20 core rules, 19 alarm date/challenge cases, 34 world-economy assertions, 20 world-geometry cases, 10 timer cases**.
- Feature-contract audit of four home portals, dedicated Settings, alarm editor/confirmation, direct Stop broadcast, one colour-tile grid, optional 3D world and separate timer.
- Original 12 Ogg assets preserved; they are actual gameplay/audio features, not filler.
- ZIP archive validity checked after packaging.

**Not done:** Full Android Gradle compilation (`android.jar`/SDK absent here), installing an APK, Android notification/foreground-service runtime tests, phone alarm background/lock-screen tests, actual GLSL GPU validation and performance, store signing/approval. Source checks do not prove that an alarm will wake a real phone. The world frame cap is only a performance-oriented code change; it has not been benchmarked on hardware.

**Stop guarantee:** The new broadcast Stop is designed to avoid starting a service to stop another one, but it still requires phone testing and the platform can block some notifications or background behavior. The alarm service also retains a safety timeout, so it will not ring indefinitely if UI never appears.

**File size:** ZIP approximately 11 MB because of six longer atmospheric soundscapes and six short original alarm tones; APK size will be known only after Gradle builds. There is deliberately no padding to target 20 MB.

**Next:** Build using `scripts/BUILD_ME.ps1` or standalone `Anchor18_Extract_And_Build.ps1`, follow `docs/DEVICE_QA_18.md`, record and fix any failures before distribution.
