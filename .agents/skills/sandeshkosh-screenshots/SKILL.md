---
name: sandeshkosh-screenshots
description: Opt-in workflow for generating and updating multi-theme (Light, Dark, AMOLED) Roborazzi screenshots in SandeshKosh. Always asks user permission before running screenshot generation.
---

# SandeshKosh Multi-Theme Screenshot Skill (Roborazzi + Robolectric)

## Mandatory Permission Gate
**NEVER run `generateStoreScreenshots`, `publishCuratedScreenshots`, or `recordRoborazziDebug` automatically or unprompted.**

Before generating or updating screenshots, you MUST explicitly ask the user for permission first (e.g., *"Would you like me to run `./gradlew generateStoreScreenshots` to regenerate the multi-theme screenshots now?"*) and proceed **only** after the user approves.

## Commands (Only Run After User Approval)

### 1. Generate All Screenshots Locally (`app/build/outputs/roborazzi/`)
```bash
JAVA_HOME=/opt/android-studio/jbr ./gradlew generateStoreScreenshots
```

### 2. Generate Targeted Screen Screenshots Only (Faster)
```bash
JAVA_HOME=/opt/android-studio/jbr ./gradlew recordRoborazziDebug --tests "com.sandeshkosh.app.screenshots.SandeshKoshScreenshotTest"
```

### 3. Publish Curated Screenshots into `docs/screenshots/`
```bash
JAVA_HOME=/opt/android-studio/jbr ./gradlew publishCuratedScreenshots
```

## Privacy & Safety Rules
- Use 100% fictional Indian names, phone numbers, synthetic bank masks (`••1234`, `••5678`, `••9012`, `••3456`), and synthetic balances in `FakeScreenshotFixtures.kt`.
- Keep all Roborazzi/Robolectric/Compose UI Test dependencies strictly in `testImplementation` / `debugImplementation` (never `implementation`).
- Everyday `./gradlew testDebugUnitTest` must continue excluding `**/screenshots/**`.
