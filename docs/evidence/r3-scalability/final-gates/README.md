# R3 final gates

These gates ran on the exact tree at commit `39028c160167ae904a92813bc7370fddfbe01118`, the last commit of R3, which holds the code, the tests and
the evidence. The commit that adds this directory, and the ROADMAP range that follows it, change documentation
only. Every run went through the host's memory-bounded Maven wrapper (768 MiB, no swap, 600 s).

| Gate | Command | Exit | Tests (failures/errors/skipped) | Bounded receipt |
|---|---|---|---|---|
| Java only | `mvn -B clean verify` | 0 | surefire 393 (0/0/0), failsafe 2 (0/0/0) | returncode 0, oom_kill_delta 0 |
| Native | `mvn -B clean verify -Pnative` (`SIYOLLVM_CLANG`: clang 19.1.7) | 0 | surefire 790 (0/0/0) in 30 suites, failsafe 2 (0/0/0) | returncode 0, oom_kill_delta 0 |
| Gate requires clang | `scripts/check-native-gate-requires-clang.sh` | 0 | — | — |

Native suites relevant to R3:

| Suite | Tests | Time |
|---|---|---|
| IndexScalingNativeTest | 4 | 1.8 s |
| RuntimeStringIndexNativeTest | 2 | 1.1 s |
| GcStressNativeTest | 146 | 68.7 s |
| NativeCorpusTest | 102 | 45.3 s |
| ModulesNativeTest | 17 | — |
| LedgerAppNativeTest | 27 | — |
| LedgerOracleNativeTest | 27 | — |
| MemoryBoundsNativeTest | 8 | — |

`reports-summary.json` is a programmatic aggregate of each gate's Surefire and Failsafe XML.

The other R3 evidence is in sibling directories:

| Directory | Contents |
|---|---|
| `../red/` | RED runs before the fix |
| `../scaling/` | non-ASCII indexing, old and new wall time and units per operation |
| `../sorting/` | distinct-key sorting, old and new, against the Python oracle, with repeated runs |
