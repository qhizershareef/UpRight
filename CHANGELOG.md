# Changelog

All notable changes to **UpRight** will be documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.3.0] - 2026-11-27

### Added
- **Guided Onboarding & Local Personalization:** Redesigned minimal card-based onboarding with optional Age Group, Daily Routine, and Gender selectors processed strictly on-device (`ProfileRecommendationEngine`) to suggest balanced strictness and daily step targets—plus inline Notifications, Overlay, Physical Activity, and starter toggles.
- **One-Time Interactive Home Guide:** Clean 3-tip walkthrough card on first visit explaining Live Tilt Gauge, Mobility & Daily Steps, and navigation tabs.
- **Android Do Not Disturb & Workdays Auto-Pause:** Automatically respects Android Do Not Disturb (`NotificationManager`) and adds an optional Mon–Fri work-hours monitoring schedule in Settings.

## [1.2.0] - 2026-11-27

### Added
- **Call & Voice Auto-Pause:** Automatically pauses posture nudges and postpones walk-break lock screens during active phone or VoIP calls (`AudioManager` mode check, configurable in Settings).
- **Quick Settings Tile & Home Screen Widget:** Added an Android Quick Settings tile (`UpRightTileService`) to toggle monitoring with one tap, plus a glanceable home-screen widget displaying today's UpRight Score, Daily Steps Accounted, and status.
- **Offline CSV / JSON Backup Export:** Export daily summaries (CSV) or full telemetry + events backup (JSON) directly in Insights via Android's Storage Access Framework (`zero INTERNET` or storage permissions).

## [1.1.0] - 2026-11-27

### Added
- **20-20-20 Eye-Strain Guard & Dark-Room Tilt Guard (Phase 6):** Continuous screen-time break nudges (`>= 20m`, resets after `>= 5m` screen off) and fast one-shot `TYPE_LIGHT` alerts when sustained downward posture tilt occurs in dim lighting (`< 5 lux`).
- **Guided Walk-Break Micro-Stretches:** Rotating 30-second ergonomic stretch cues (`Chin Tucks`, `Shoulder Rolls`, `Neck Side-Stretch`, `Chest Opener`) inside timed walk-break overlays.
- **Full-Screen Break Dialog & Configurable Hold Time (`0–15s`):** Full-screen walk breaks enabled across all strictness modes with defaults of `0s` (Dismissible) on Low, `5s` hold on Medium, and `10s` hold on High, customizable in Advanced Settings.
- **In-App Latest Release Link:** Settings **About** card displays installed version + build and links directly to the latest GitHub Releases page (`github.com/qhizershareef/UpRight/releases/latest`) while preserving zero `INTERNET` permission.

### Fixed
- **Dark-Mode Text Contrast:** Explicitly propagated `onSurface` / `onBackground` content colors across translucent hero cards, `MinimalCard`, and the floating bottom navigation pill.
- **Anti-Bypass Lock Persistence & Unlock Grace:** Locking/unlocking mid-break pauses countdown and immediately restores the walk-break dialog upon unlock (unless step goals were reached while locked), and overdue sedentary breaks wait through a `30s` unlock grace check.

## [1.0.0] - 2026-11-26

### Added
- **Posture Monitoring Engine:** Passive one-shot `TYPE_ROTATION_VECTOR` / `TYPE_GRAVITY` polling while unlocked, sliding-window downward pitch evaluator, cooldown suppression, and posture recovery detection.
- **Context & Lying-Down Filters:** Excludes landscape orientation, side-lying roll in portrait lock, stationary flat-on-desk placement, inverted/pocket holds, overhead viewing, and recurring 3-of-7-day bedtime pause patterns.
- **Calibration & Ergonomic Helper:** One-tap neutral pitch calibration paired with neck-load reference context and an optional foreground-only CameraX + bundled ML Kit head alignment guide.
- **Strictness Profiles & Mobility Breaks:** Low, Medium, and High strictness presets controlling posture trigger timing and hourly sedentary walking breaks (`TYPE_STEP_COUNTER` step verification, optional break overlay, sleep-hours exclusion, and hold-to-unlock escape hatch).
- **Dashboard, Insights & Settings:** Elevated translucent dashboard cards, floating navigation pill, 7-day trend chart, daily steps accounted, bundled offline **Plus Jakarta Sans** and **DM Sans** typography, Light/Dark/System themes, collapsible Advanced Settings, and Settings About/Version card.
