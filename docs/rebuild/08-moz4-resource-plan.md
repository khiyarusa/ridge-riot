# 08 — Moz4 resource plan: Ridge Riot agent beside Ironfront agent

Amin decision 2026-12-30: Ridge Riot rebuild agent runs on Moz4, same server
as Ironfront. Moz4: 4GiB RAM, 1.25 vCPU, 15GiB disk, Ubuntu 24.04 Dallas,
Altare id 141accda-2e96-4935-8e8d-8d8b79b5cf8f, OpenCode v2.7.0, both
TokenRouter providers configured. Ironfront agent already runs there
(slice 00-03, log /root/ironfront-agent.log, clone /root/Ironfront).

## Fit both agents (hard rules)
- Memory: each agent process tree capped ~1.4GiB (systemd-run MemoryMax or
  ulimit -v equivalent in runner), Gradle daemon OFF (--no-daemon),
  org.gradle.jvmargs=-Xmx768m for Ridge Riot builds, Kotlin daemon off
  (kotlin.compiler.execution.strategy=in-process), Node heap cap for
  Ironfront unchanged. Leave >=600MiB headroom for OS/sshd.
- CPU: 1.25 vCPU shared. Nice both agents (nice -n 10), builds limited to
  1 worker (org.gradle.workers.max=1). Heavy builds staggered by lockfile:
  /root/.heavy-build.lock flock — whoever holds it builds, other agent does
  docs/tests-light/editing. Lock held max 20min, stale lock auto-expires.
- Disk 15GiB guard: Ridge Riot clone+build <=2.5GiB (no emulator, no NDK
  unless Rust-core gate passes, Android SDK cmdline only, clean build dirs
  after APK artifact upload), Ironfront budget unchanged, free disk alarm
  at <2GiB: clean Gradle/npm caches first, never delete other project.
  Weekly cache cleanup in runner (gradle caches >7d, npm cache verify).
- Provider rate limits: Ridge Riot uses provider beta key, Ironfront alpha
  (swap if 429 pattern shows), patient retry with backoff, no subagents
  either side, stagger stage-boundary restarts by >=10min.
- Android builds: prefer GitHub Actions for assembleRelease/emulator
  screenshots (repo is private: Actions minutes are Amin's; keep runs lean:
  path filters, concurrency cancel-in-progress, cache Gradle). Local Moz4
  builds only compile+unit tests when lock free.
- Supervision: add Ridge Riot to 15-min fleet watch (Amin approval needed
  for schedule edit): check log growth + GitHub + CI + PROGRESS, restart
  dead/stuck >20min, red CI fix-first, notify stage completion/problem/
  blocker/screenshots only. Slice hard stop after stage 02.

## Exact launch plan (second agent on Moz4)
1. Files API write /root/ridge-riot-prompt.txt: clone/pull khiyarusa/
   ridge-riot, read docs/rebuild/README.md + MASTER-PROMPT.md, stages
   00-02 ONLY, hard stop screenshots for Amin, stage 03+ forbidden,
   DeepSeek V4.1 Flash 1214 High, no subagents, never read binary files,
   commit+push per stage, green CI + PROGRESS evidence + fa/en screenshots,
   429 patient retry, disk/memory caps above, heavy-build flock, marker
   /root/.ridge-riot-slice-done on completion.
2. Files API write /root/ridge-riot-run.sh: detached runner, log
   /root/ridge-riot-agent.log, clone/pull /root/ridge-riot, git/gh auth
   (existing Moz4 credentials, never printed), duplicate-agent pgrep guard,
   resume loop until slice marker, nice -n 10, memory cap wrapper.
3. Boot hook: append detached proot launch to /.sandbox/start.sh beside
   Ironfront hook (idempotent, marker-guarded), restart Moz4 once in a
   window where Ironfront agent is between heavy steps; verify BOTH logs
   growing after restart (Ironfront resumed, Ridge Riot started).
4. Verify: log shows docs read + stage 00 start, free RAM/disk reported,
   no duplicate agents. Report to Amin with numbers.
