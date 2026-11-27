# Changelog

All notable changes to **UpRight** will be documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-11-27

### Added
- **Posture Monitoring Engine:** Passive one-shot `TYPE_ROTATION_VECTOR` / `TYPE_GRAVITY` polling while unlocked, sliding-window downward pitch evaluator, cooldown suppression, and posture recovery detection.
- **Context & Lying-Down Filters:** Excludes landscape orientation, side-lying roll in portrait lock, stationary flat-on-desk placement, inverted/pocket holds, overhead viewing, and recurring 3-of-7-day bedtime pause patterns.
- **Calibration & Ergonomic Helper:** One-tap neutral pitch calibration paired with neck-load reference context and an optional foreground-only CameraX + bundled ML Kit head alignment guide.
- **Strictness Profiles & Mobility Breaks:** Low, Medium, and High strictness presets controlling posture trigger timing and hourly sedentary walking breaks (`TYPE_STEP_COUNTER` step verification, optional break overlay, sleep-hours exclusion, and emergency unlock hold).
- **Dashboard, Insights & Settings:** Elevated translucent dashboard cards, floating navigation pill, 7-day trend chart, daily steps accounted, bundled offline **Plus Jakarta Sans** and **DM Sans** typography, Light/Dark/System themes, collapsible Advanced Settings, and Settings About/Version card.
