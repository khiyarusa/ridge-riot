# 02 — Target architecture (lighter + maximum)

## Principles
- Same identity: Ridge Riot, package `com.qoder.climbcar`, Persian-first,
  offline, no ads/IAP/account, upgrade-in-place with save migration.
- Lighter than v5/v11 on every axis: APK, startup, RAM, battery, frame time.
- Fast core where it matters: physics/terrain/economy simulation in pure
  Kotlin with zero-allocation hot loops (already the house style); evaluate
  a Rust core via JNI ONLY if profiling shows Kotlin physics >2ms/frame on
  weak devices — decision gate in stage 01 with numbers, not fashion.
  Default: stay Kotlin (APK +~0, no ABI splits, simpler CI on Moz4).
- Renderer: keep Canvas but restructure into retained scene layers with
  cached paths/pictures per layer, dirty-region redraw for HUD, and a
  frame-budget governor. Evaluate OpenGL ES 2.0 batch renderer behind the
  same scene graph in stage 02 slice; ship whichever wins on measured
  weak-device frame time. No game engine, no heavy dependency.
- Modular split of god-files: engine/ (loop, input, save), sim/ (physics,
  terrain, economy, progression), render/ (scene layers, car artist, menu),
  audio/, ui/ (layout, strings fa/en). Each file <600 LOC target.

## Budgets (hard gates, measured in CI/emulator + reported per stage)
- Release APK (universal) <= 2.0MB; AAB with splits <= 1.6MB download.
  R8 minify + shrinkResources ON, resource configs fa+en only.
- Audio <= 450KB total: OGG/Opus loops, deduplicate engine/wind loops,
  procedural synth for clicks/ticks where indistinguishable.
- Fonts <= 260KB: 2 subset Vazirmatn weights (Regular+Bold) + system fallback.
- Cold start to menu <= 600ms on weak device profile; first frame <= 300ms.
- Frame: 60fps sustained weak profile (2GB RAM class), 120fps where display
  allows; p95 frame <= 16.6ms weak / <= 8.3ms at 120Hz; zero allocations in
  physics+render hot loop (verified by allocation counter in debug build).
- RAM <= 120MB peak weak profile; battery: <4%/10min gameplay weak profile.
- Physics step <= 1.5ms at 120Hz substeps on weak profile.

## Compatibility
- minSdk stays 21 unless a measured blocker appears; targetSdk latest stable.
- Save migration v5 -> rebuild: read all legacy keys, map to versioned save
  v2 (atomic file + backup copy + checksum), never lose coins/cars/records.
- Deterministic simulation: fixed timestep, seeded terrain/daily; same seed
  + inputs = same run (enables ghost/replay and property tests).
