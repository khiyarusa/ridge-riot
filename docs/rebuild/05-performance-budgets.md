# 05 — Performance & lightness plan

Measured gates (see 02): APK<=2.0MB, AAB download<=1.6MB, audio<=450KB,
fonts<=260KB, cold start<=600ms weak, 60fps weak / 120fps capable,
p95 frame<=16.6ms weak, RAM<=120MB, battery<4%/10min, physics<=1.5ms.

How:
- R8 full mode + shrinkResources + resConfigs fa,en; remove unused WAV,
  dedupe loops, OGG/Opus encode, synth UI ticks.
- Subset fonts to fa+en glyphs, 2 weights.
- Zero-allocation hot loop: pooled particles/track marks, primitive arrays,
  cached Path/Paint/Shader, no string formatting per frame (cached HUD text,
  update on change), no boxing in physics.
- Retained layer caching: static backdrop layers to offscreen pictures,
  redraw only moving layers; dirty HUD regions.
- Terrain chunking: generate/sample only viewport + margin, binary search
  pickups (keep), spatial buckets for decorations/destructibles.
- Quality governor: auto level by measured frame time with hysteresis,
  5 levels incl. ultra-light; manual override stays.
- Startup: lazy audio/font load after first frame, no work on main thread
  beyond menu scene, baseline profile generated in CI.
- CI gates: APK size check, lint, unit+property tests, screenshot smoke on
  emulator (menu/garage/run fa+en), frame-time benchmark on emulator profile
  reported in PROGRESS (emulator numbers labelled as such, never as device).
