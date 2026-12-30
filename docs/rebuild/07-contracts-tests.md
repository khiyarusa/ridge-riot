# 07 — Contracts & tests (Rattle-style)

Every core system ships requires/ensures contracts in code docs + tests.
Property-based tests (deterministic seeds, JVM) for:
- Physics: no air control (pedals in air bounded angular change), energy
  sanity (no NaN/inf ever), suspension bounded travel, slip force cap,
  gearbox monotonic RPM/gear, crash detection causes, determinism
  (same seed+inputs -> identical trajectory hash).
- Terrain: height function continuity, slope bounds per biome, coin/flag
  ordering, chunk generation determinism, feature placement validity.
- Economy: balance never negative, rewards exactly-once, prices/tuning
  monotonic, daily challenge deterministic per UTC day, migration preserves
  coins/cars/records/achievements for random legacy fixtures.
- Save: round-trip, checksum corruption -> backup recovery, atomicity.
- Replay/ghost: recorded inputs reproduce run hash; editor track code
  round-trip; leaderboard ordering stable.
- UI/i18n: no missing string keys fa/en, digit formatting, RTL layout
  bounds (no clipped/vertical text) via layout unit tests + screenshots.
Existing 100 tests must keep passing or be migrated with reason recorded.
CI: unit+property tests, lint, assembleRelease + size gate, emulator
screenshot smoke fa/en. Green CI + PROGRESS evidence per stage.
