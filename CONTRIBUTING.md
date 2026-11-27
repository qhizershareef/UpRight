# Contributing to UpRight

Thank you for helping make **UpRight** better! UpRight is a privacy-first, battery-conscious Android posture and mobility awareness app.

## Core Guardrails

Before submitting a pull request, please ensure your changes preserve these core invariants:

1. **Zero Background Camera Access:** Never initialize or bind `CameraX`, `Camera2`, or ML Kit inside a `Service`, `BroadcastReceiver`, or `WorkManager` job. Camera usage is strictly optional and confined to the foreground Calibration screen.
2. **One-Shot Sensor Polling Only:** Never leave a `SensorEventListener` continuously registered in the background. Capture a single reading, unregister immediately, and pause all polling while the screen is off or locked.
3. **100% On-Device Privacy:** Do not add `android.permission.INTERNET`, analytics SDKs, crash reporters, or cloud sync dependencies.
4. **Pure Kotlin Domain Layer:** Keep everything under `app/src/main/java/com/upright/domain/` free of `android.*` imports so core logic remains fast and deterministic on the JVM.
5. **Overlay & Service Hygiene:** Never call `Toast.makeText` from background services (route background visual nudges via `OverlayToastManager`), and ensure `SYSTEM_ALERT_WINDOW` / `specialUse` foreground service checks and lifecycle cleanup remain safe.

## Development & Verification

```bash
# Run all JVM unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Run Android Lint checks
./gradlew lintDebug
```

## Pull Request Checklist

- [ ] Unit tests added or updated for domain/controller logic changes.
- [ ] `./gradlew testDebugUnitTest`, `./gradlew assembleDebug`, and `./gradlew lintDebug` pass locally.
- [ ] Merged manifest contains no `android.permission.INTERNET`.
- [ ] `CHANGELOG.md` / `README.md` updated if user-facing behavior changed.
