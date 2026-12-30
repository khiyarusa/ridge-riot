# Ridge Riot — Rebuild (بازسازی حداکثری)

Amin order 2026-12-30: rebuild most of Ridge Riot lighter and to the maximum
level it can possibly reach. This folder is the single source of truth.
Code is untouched until the building agent starts stage 00.

- Backup: branch `backup-v5-pre-rebuild` at 3420d71 (pushed), tags `v5.0.0`,
  `v11.0.0-legacy` already exist. Never delete/force-push them.
- Package id stays `com.qoder.climbcar` so players upgrade in place and keep
  progress. Save migration from v5 SharedPreferences is mandatory.
- 14 big stages (00-13), not 60. First slice = stages 00-02, then HARD STOP
  with screenshots for Amin's visual approval. Stage 03+ forbidden before it.
- Persian-first + full English. Offline-first, no account, no ads, no IAP.
- Building agent: DeepSeek V4.1 Flash 1214 free, High, NO subagents, on Moz4
  sharing the box with the Ironfront agent (see 08-moz4-resource-plan.md).
- A stage is done only with pushed commit + green CI + PROGRESS evidence +
  screenshots/perf numbers. Agent claims alone never count.

Read order: 01 audit -> 02 architecture -> 03 gameplay -> 04 graphics/audio
-> 05 performance -> 06 save/economy/accessibility -> 07 contracts/tests
-> 08 Moz4 resource plan -> stages/ -> ../MASTER-PROMPT.md
