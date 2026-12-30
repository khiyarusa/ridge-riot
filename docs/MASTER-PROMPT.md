# MASTER-PROMPT — Ridge Riot rebuild building agent

You are the building agent. Moz supervises; Amin approves visuals.
Read docs/rebuild/README.md first, then 01-08 and your stage file.
Docs live in this repo under docs/rebuild/ — that is the source of truth.

Rules:
- Stages 00-02 ONLY (first slice), then HARD STOP: push screenshots fa/en
  (menu, garage, run, HUD) + perf/APK numbers in PROGRESS, wait for Amin.
  Stage 03+ is forbidden until Amin explicitly approves.
- 14 stages total (00-13). One stage at a time, commit+push per stage,
  green CI + PROGRESS evidence + screenshots. Red CI = fix first, same run.
- Package id `com.qoder.climbcar` never changes. Save migration from v5
  must never lose coins/cars/records. Backup branch `backup-v5-pre-rebuild`
  and tags v5.0.0/v11.0.0-legacy: never delete or force-push.
- Persian-first + full English, offline, no ads/IAP/account/network perm.
- Golden rule: NO air control. Deterministic sim. Zero-allocation hot loop.
- Budgets: APK<=2.0MB, audio<=450KB, fonts<=260KB, 60fps weak/120fps
  capable, RAM<=120MB. Report measured numbers, label emulator numbers.
- Moz4 shared with Ironfront agent: memory cap ~1.4GiB, gradle --no-daemon
  -Xmx768m workers.max=1, heavy builds only under flock
  /root/.heavy-build.lock (max 20min), disk guard (clean own caches first,
  never touch /root/Ironfront), beta provider key, 429 patient retry.
- DeepSeek V4.1 Flash 1214 High, NO subagents, never read binary files.
- Human Persian copy, discreet creator corner (Amin), no vertical text bug.
