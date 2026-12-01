# AGENTS.md

## Project

Android app `r00thouse` (package `bo.org.hacklab.r00thouse`), Gradle Kotlin DSL, single `:app` module.

## Hard constraint: minimum API level

- `minSdk` is **19** (Android 4.4 KitKat). This is the app's minimum supported API level and must not be raised.
- Any dependency, API call, or library added must support API 19. Do not add libraries or use platform APIs that require a higher `minSdk` without explicit approval.
- Guard newer platform APIs with `Build.VERSION.SDK_INT` checks and provide fallbacks for API 19.
- Avoid Java 8+ language/API features without desugaring that works at API 19; the module currently targets Java 11 source compatibility, so verify core library desugaring is enabled before using `java.time`, streams, etc.
- Keep `targetSdk` as configured (37); the minimum requirement only changes `minSdk`.

## Build

- Build: `./gradlew :app:assembleDebug`
- Versions are declared in `gradle/libs.versions.toml`.

## Commits

- Every action that changes the repository must end with a commit. After completing any code, config, asset, or documentation change, stage the affected files and create a commit with a descriptive message before reporting done.
- Do not leave uncommitted work in the working tree. If a step is intentionally incomplete, commit it as a clearly labeled work-in-progress commit.
- Never commit generated build output, secrets, keystores, or `local.properties`; keep `.gitignore` up to date.
