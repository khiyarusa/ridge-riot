# 01 — Audit of current Ridge Riot (2026-12-30, HEAD 3420d71)

## History that shapes the rebuild
- Repo is private, 2 commits: v5.0 source snapshot import + recovery note.
- v6-v11 source was LOST with a suspended account; only the v11.0 debug APK
  binary survives as release `v11.0.0-legacy` (3,416,288 bytes). v5.0 APK
  release asset is 3,587,410 bytes. Rebuild target must surpass v11, not v5:
  README states v11 had fuel/nitro/tuning/graded tracks that v5 lacks.
- Backup taken before rebuild: branch `backup-v5-pre-rebuild` = 3420d71.

## Size / code numbers (measured)
- 89 files, repo 6.0MB incl .git. Main Kotlin: 10,931 LOC in 25 files.
- Largest: GameRenderer 2,215; MenuRenderer 2,027; GameView 1,183;
  CarArtist 1,115; GameWorld 678; Backdrop 577; Car 546; SoundManager 495;
  ProgressStore 365; UiLayout 322; Terrain 219.
- Tests: 1,298 LOC, 100 @Test JVM tests, no device needed. Good base.
- Assets: fonts 496KB (4x Vazirmatn TTF ~123KB each + OFL), raw WAV 1.5MB
  (16 samples; engine_hi == engine_loop size 176,444B, wind_loop same size:
  likely duplicated/similar loops wasting ~350KB).
- Zero runtime dependencies. AGP 8.5.2, Kotlin 1.9.24, compile/target 34,
  minSdk 21, JDK17. Release build: minify OFF, no shrinkResources, debug APK
  is what ships (3.59MB). No AAB, no splits, no baseline profile.
- CI: tests + assembleDebug on push/PR/tag, uploads APK artifact; tag attaches
  debug APK to release. No lint gate, no perf/size gate, no screenshot gate.

## Features present (v5)
- 5 cars (Coral/Mint/Midnight/Sand/Ghost, same chassis, engine/grip scales,
  prices 0/15/40/70/120 coins), 3 biomes (Meadow/Desert/Snow, grip
  1.0/0.95/0.82, goals 300/450/600m), procedural terrain + coins + flags.
- Physics: 120Hz fixed step accumulator, per-wheel inertia/angular velocity,
  slip-based tire force capped grip*normal, 7-gear auto gearbox + torque
  curve + engine braking + ignition cut, weight transfer, asymmetric
  spring/damper suspension + progressive bump stops, wheel lock, snow grip,
  NaN guard, crash = roof hit or >1.4s inverted. Golden rule: NO air
  control (AIR_REACTION=0.05), tested: full pedal in air at 90km/h keeps
  angular velocity <0.30 rad/s, angle <0.10 rad.
- Controls: analog sliding pedals (brake left, gas right), 3.5% dead zone,
  sensitivity profiles soft/normal/sharp (power 1.35/1.0/0.78), multitouch
  per-pointer tracking.
- Menu: 6 tabs (home/garage/profile/achievements/settings/help), daily
  deterministic UTC challenge, 14 achievements, driver rank + editable name
  (18 chars), 9 lifetime stats, run goals every 100m + biome goal.
- Graphics: all Canvas Path/Paint/Shader, no bitmaps except launcher icons.
  13-part palette per biome, 4-stop sky gradient, 3-layer sun, volumetric
  clouds, 3-6 parallax ridges, horizon fog, full-screen color grade, stars,
  birds, layered soil strata, cloud shadows, grass tufts/flowers/cacti/
  pines, detailed car (treads, brake disc+fixed caliper, panels, glass,
  driver, lights, roof luggage, antenna flex, dirt build-up), TrackMark tire
  tracks (caps 0/70/120/180 by quality, 9-12s life), 3-layer particles.
- Quality: 4 levels + auto (isLowRamDevice/heap/screen), frame budgets
  21/17/16/16ms, terrain sampling 0.62/0.48/0.35/0.28, detail scale
  0.45/0.75/1/1.4.
- Audio/haptics: SoundPool 16 WAV, 2-layer engine by gear/RPM, wind by speed,
  skid on slip, audio focus handling, varied haptics, both toggleable.
- Save: SharedPreferences `climb_car`, keys: best_distance, coins,
  owned_cars, selected_car/biome, driver_name, achievements_claimed,
  completed_goals, daily_day/best/claimed, runs_played, total_distance,
  total_coins_earned, total_air_time, total_jumps, total_flips,
  total_crashes, top_speed_record, quality_level, control_sensitivity,
  sound_enabled, haptics_enabled, tutorial_seen. Reset keeps name+settings.
- Android: sensorLandscape, edge-to-edge API30+, cutout API28+, immersive
  fallback, VibrationEffect API26+, hardwareAccelerated, only VIBRATE
  permission, allowBackup=true, supportsRtl=true.

## Weaknesses to fix in rebuild
1. God-files: GameRenderer/MenuRenderer/GameView/CarArtist = 6,540 LOC
   (60% of code). Hard to extend safely; rebuild splits by system.
2. Release is a debug APK, minify/shrink off: APK ~3.59MB where <2MB is
   realistic (see budgets). No R8, no resource shrinking, no AAB.
3. WAV loops uncompressed and partly duplicated: 1.5MB of the APK.
   4 font weights where 2 subset weights suffice (~250KB saving).
4. Canvas-only rendering with lockHardwareCanvas: no GPU batching control,
   path tessellation repeated per frame; allocation sites remain in render
   path (28 Path/Paint/RectF/list/format sites found). 120fps phones and
   weak-phone 60fps need a measured frame budget, not hope.
5. Content ceiling: 5 same-chassis cars, 3 biomes, no fuel/nitro/tuning
   (v11 had them), no weather/day-night cycle, no challenges beyond daily,
   no ghost/replay, no editor, no local leaderboard beyond best distance,
   economy is coins-only with nothing to sink into late game.
6. Physics is good but single-car-model: no mass distribution per vehicle,
   no drivetrain types (FWD/RWD/AWD), no tire/suspension tuning effect,
   terrain features limited (no bridges, water, ice sheets, mud, ramps
   variety, destructibles, moving obstacles).
7. No accessibility: no colorblind mode, no pedal size/position options,
   no reduced-motion/flash option, text scaling fixed, no gamepad/keyboard.
8. English is not a full locale; Persian strings live in code, Fa.kt handles
   digits/RLM only. No string catalog, no locale switch.
9. Save fragility: single SharedPreferences, no versioning/migration layer,
   no backup/export, no corruption recovery beyond defaults.
10. No perf telemetry in-game (frame time, allocations), no automated
    screenshot regression, lint not gated in CI.
