# Automated Multi-Theme Screenshots (Roborazzi + Robolectric)

SandeshKosh uses **Roborazzi + Robolectric** (`testImplementation` / `debugImplementation` only — zero release dependencies) to render status-bar-free screenshots of 12 core screens across **Matte Light**, **Matte Dark**, and **AMOLED** themes using 100% fictional sample data (`FakeScreenshotFixtures.kt`).

## Commands

### Generate All 36 Screenshots (`app/build/outputs/roborazzi/`)
```bash
./gradlew generateStoreScreenshots
```
This runs `recordRoborazziDebug` across all `12 screens × 3 themes` (`light/`, `dark/`, `amoled/`) at `w412dp-h915dp-420dpi`.

### Publish Curated Screenshots into `docs/screenshots/`
```bash
./gradlew publishCuratedScreenshots
```

### Verify Visual Regression Against Recorded Baselines
```bash
./gradlew verifyRoborazziDebug --tests "com.sandeshkosh.app.screenshots.*"
```

## Notes
- Everyday `./gradlew testDebugUnitTest` automatically excludes `**/screenshots/**` so PR CI stays fast.
- All fixtures in `app/src/test/java/com/sandeshkosh/app/screenshots/FakeScreenshotFixtures.kt` are completely fictional and deterministic.
