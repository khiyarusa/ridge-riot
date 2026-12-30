# PROGRESS — Ridge Riot rebuild

| Stage | Status | Commit | CI | Evidence |
|---|---|---|---|---|
| docs | done 2026-12-30 | (this commit) | n/a docs | audit+14 stages+master prompt; backup branch backup-v5-pre-rebuild=3420d71 pushed |
| 00 | done 2026-12-30 | 0144dfb | **CI blocked by GitHub account billing** (runs 52792157224 / 52813455756 / 52825715752 fail before job start: "recent account payments have failed or spending limit needs to be increased"; not a code failure, workflow re-dispatched) — local green | save v2 + v5 migration (6 tests) + atomic/checksum/backup; HUD split to HudRenderer; fa/en catalog + settings toggle (3 tests); OGG audio 131,154 B (<=450 KB); subset fonts 151,524 B (<=260 KB); R8+shrink+fa/en release APK 1,071,108 B (<=2.0 MB); lintDebug pass; package com.qoder.climbcar, VIBRATE only |
| 01 | done 2026-12-30 | (stage 01 commit) | **CI blocked by GitHub account billing** (same account-level failure, see 00); local 121/121 JVM tests green | per-chassis CarProfile (mass/inertia/axles/FWD-RWD-AWD/suspension/drag/tyres); deterministic terrain features bridge/water/ice/mud/ramps + breakable crates (pay once, reset per run); surface-kind grip/drag in Car; continuity/order/determinism/tire-tradeoff tests; physics 0.0029 ms/step host JVM (not device), 0 B alloc over 4000 steps -> Rust gate: stay Kotlin (`docs/rebuild/stage-01-rust-gate.md`) |
| 00-02 slice | in progress | | | hard stop screenshots for Amin |
| 03-13 | forbidden until Amin approves slice | | | |
