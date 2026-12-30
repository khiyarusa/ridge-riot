# Stage 02 — برش اول گرافیکی — توقف سخت

Goal: New renderer layers, lively animated menu/garage/HUD, 2 biomes polished, fa/en screenshots desktop-class + phone sizes, perf numbers. HARD STOP for Amin approval.

## Tasks
- Implement exactly this stage scope from docs/rebuild/02-07; no scope creep
  into later stages. First slice stages 00-02 only until Amin approves.
- Keep package id, save migration, Persian-first+English, offline, no ads.
- Respect Moz4 caps: memory ~1.4GiB, gradle --no-daemon -Xmx768m workers=1,
  heavy-build flock /root/.heavy-build.lock, disk guard, beta provider key.
- Never read binary files. DeepSeek High, no subagents.

## Contracts (requires/ensures)
- Requires: previous stage green CI + PROGRESS evidence; budgets in 05 hold.
- Ensures: deterministic sim preserved; no air control; save never loses
  progress; fa/en strings complete; zero-allocation hot loop maintained.

## Tests & evidence
- Unit + property tests per 07 for touched systems; existing tests pass.
- Pushed commit + green CI + PROGRESS row with real numbers (APK size,
  frame/perf where relevant) + fa/en screenshots for any UI change.
- Stage 02 done only with that evidence. HARD STOP after this stage: screenshots to Amin, stage 03+ forbidden until explicit approval.
