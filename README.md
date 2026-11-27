# UpRight

**Passive, privacy-first posture and mobility awareness for Android.**

UpRight helps you stay **Up** and **Right** by noticing prolonged downward phone tilt and extended stationary periods while you use your phone—without policing screen time, syncing to the cloud, or running cameras in the background.

## Philosophy

* **Habit-Building, Not Policing:** Gentle, auto-dismissing toast-style nudges with built-in cooldowns instead of loud alarms or nagging banners.
* **100% On-Device & Private:** Zero cloud sync, zero analytics, zero internet permission (`tools:node="remove"` enforced), and **no background camera usage**.
* **Battery-Conscious:** Uses brief one-shot sensor polling only while your screen is unlocked, stopping automatically when the screen turns off.
* **Context-Aware:** Ignores landscape mode, side-lying roll in portrait lock, flat-on-desk placement, inverted/pocket holds, and overhead viewing—and learns recurring bedtime schedules to auto-pause.

## Features

* **Sliding-Window Tilt Detection:** Evaluates sustained downward angles (`TYPE_ROTATION_VECTOR` / `TYPE_GRAVITY`) over a configurable window rather than reacting to brief glances.
* **Strictness Modes & Advanced Controls:** Choose **Low**, **Medium**, or **High** presets, or customize trigger duration, angle thresholds, sampling intervals, and delivery modes in collapsible Advanced Settings.
* **Walking Reminders & Daily Steps Accounted:** Tracks stationary stretches via `TYPE_STEP_COUNTER` deltas, prompts or enforces timed movement breaks on Medium/High strictness, and accounts for daily steps on the Dashboard and Insights tabs.
* **Quick Calibration & Optional Face-Alignment Guide:** Capture your neutral eye-level baseline in one tap, with an optional foreground-only CameraX + bundled ML Kit head alignment helper.
* **Insights, Themes & Offline Typography:** 7-day posture score trends, daily metrics breakdown, event timeline filters, System/Light/Dark themes, custom adaptive icon, and bundled **Plus Jakarta Sans** + **DM Sans** fonts.

## Tech Stack

* **Language:** Kotlin (Coroutines & Flow)
* **UI:** Jetpack Compose (Material 3)
* **Sensors:** Android `SensorManager` (`TYPE_ROTATION_VECTOR`, `TYPE_GRAVITY`, `TYPE_STEP_COUNTER`)
* **Optional Calibration:** Foreground-only CameraX + bundled ML Kit Face Detection
* **Persistence:** Room & Preferences DataStore
* **Background Service:** Android `specialUse` Foreground Service (API 26–36, screen-state aware)

## Project Documentation

* [`CONTRIBUTING.md`](./CONTRIBUTING.md) — Core engineering guardrails, verification steps, and PR checklist.
* [`CHANGELOG.md`](./CHANGELOG.md) — Version history and release notes.

## Building Locally

Requires Android SDK (API 36) and JDK 17.

```bash
# Clone the repository
git clone https://github.com/qhizershareef/UpRight.git
cd UpRight

# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build signed release APK (copy keystore.properties.example to keystore.properties first)
./gradlew assembleRelease

# Run lint checks
./gradlew lintDebug
```

## Developer

Maintained by **[Qhizer Shareef](https://github.com/qhizershareef/)**.

## Disclaimer

UpRight is a general wellness and habit-awareness tool. It is **not** a medical device and is not intended to diagnose, treat, cure, or prevent any medical or musculoskeletal condition.

## License

This project is open source and available under the [MIT License](LICENSE).
