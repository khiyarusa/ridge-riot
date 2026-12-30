# Stage 01 — Rust core decision gate

Gate from `02-target-architecture.md`: evaluate a Rust/JNI physics core only if
Kotlin physics measures **> 2 ms/frame on a weak device**. Default is Kotlin.

## Measured numbers (host JVM, not device/emulator)

- Tool: `Stage01PhysicsTest.physicsStepStaysFarBelowBudgetOnHostJvm`, JDK 17
  (OpenJDK 17.0.21.1), 20,000 fixed 120 Hz steps after 3,000-step warm-up.
- Result: **0.0029 ms per physics step** (57.4 ms / 20,000 steps).
- Two 120 Hz substeps per 60 fps frame: **~0.0058 ms/frame** on this host.
- Allocation counter (`physicsHotLoopAllocatesZeroBytesPerStep`): **0 bytes**
  allocated across 4,000 measured steps after warm-up.
- Weak-device/emulator number: **not measured** — no emulator is installed on
  Moz4 (resource plan forbids emulator/NDK installs). Host numbers are labelled
  as host numbers and never presented as device numbers.
- Even a 100x slower weak device would be ~0.58 ms/frame, still below the
  1.5 ms/frame budget. The 2 ms gate does not trigger.

## Decision

**Stay on pure Kotlin.** No Rust toolchain, no JNI, no ABI splits, no APK growth.
Re-open only if a measured weak device exceeds 2 ms/frame; the benchmark test
and R8 release size gate stay in CI so a regression is caught early.
