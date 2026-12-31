# Stage 02 — Rust core gate benchmark (physics + terrain)

Gate from `02-target-architecture.md`: ship a Rust/JNI core only if it is
measurably lighter/faster for the whole product, not just a micro-kernel.
Stage 01 measured Kotlin at ~0.003–0.004 ms/step on the host JVM and stayed on
Kotlin. Stage 02 repeats the comparison with a real Rust port (not estimates).

## Method (same workload, host only)

- Workload A — terrain: 2,000,000 `surfaceY(x)` samples (meadow, seed 2024).
- Workload B — physics: 3,000 warm-up + 20,000 measured CORAL steps at 120 Hz,
  full throttle, meadow seed 2024.
- Kotlin: `Stage02CoreBenchTest` (JDK 17 Temurin 17.0.21.1, Gradle test JVM).
- Rust: `tools/rust-bench` release build (rustc 1.100.1, `opt-level=3`, LTO,
  `codegen-units=1`, `panic=abort`, symbols stripped). The port mirrors the
  meadow terrain hash/features, CORAL chassis, two-wheel suspension, tyre/slip,
  chassis contacts, gearbox, drag, crash check. It is an independent port, not
  bit-for-bit identical over 23k chaotic steps (x_final 177.4 Kotlin vs 173.5
  Rust, ~2% divergence), used only for cost/benefit measurement.
- Native size: stripped Rust `cdylib` from the same source tree measured on the
  host (x86_64). Android arm64-v8a would be comparable (±~30%), and would still
  need NDK + JNI + ABI packaging in CI.

## Measured numbers (host, not device/emulator)

| Metric | Kotlin (host JVM) | Rust (host release) | Delta |
|---|---:|---:|---:|
| Terrain sample | 149.965 ns/sample | 100.842 ns/sample | Rust 1.49× faster |
| Physics step (main run) | 0.00295 ms/step | 0.001576 ms/step | Rust 1.87× faster |
| Physics step (repeat) | 0.00259 ms/step | 0.001549–0.001570 ms/step | Rust ~1.65× faster |
| Physics step (Stage 01 host test) | 0.00356 ms/step | — | both ≤0.004 ms |
| Two substeps per 60 fps frame | ~0.0059 ms/frame | ~0.0031 ms/frame | **saving ~0.0028 ms/frame** |
| Budget | 1.5 ms/frame physics | — | saving is **0.19%** of budget |
| Native library cost | 0 B | 359,936 B stripped .so | +33% on the 1.079 MB APK |

## Decision

**Stay pure Kotlin; do not ship JNI/Rust in the slice.**

Reason with numbers:
- Kotlin physics is already 0.006 ms/frame at 120 Hz substeps, ~0.4% of the
  1.5 ms/frame budget. Even a 100× slower weak device stays around 0.6 ms.
- Rust is genuinely ~1.5–1.9× faster in the micro-kernel, but the absolute
  saving is ~0.003 ms/frame, invisible next to Canvas rendering and audio.
- The Rust `.so` costs ~360 KB (+33% APK over the current 1,078,750 B release),
  requires NDK/ABI splits and JNI marshalling every step, and adds CI weight that
  Moz4 cannot build locally. Whole-product lightness wins.
- The gate remains reproducible: `cd tools/rust-bench && cargo run --release`
  and `./gradlew testDebugUnitTest --tests '*Stage02CoreBenchTest'`. Re-open if
  a measured weak device ever exceeds 2 ms/frame physics; current evidence says
  it will not.
