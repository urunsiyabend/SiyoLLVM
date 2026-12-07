# F6 final gates

These gates ran on the exact tree at commit `c57f7a11dfdbedd11cb1608abdfd1e664f46c4de`, the last commit of F6. That commit holds the code, tests,
evidence and docs. The commit that adds this directory, and the ROADMAP range that follows it, change
documentation only. Every run went through the host's memory-bounded Maven wrapper (768 MiB, no swap, 600 s).

| Gate | Command | Exit | Tests (failures/errors/skipped) | Bounded receipt |
|---|---|---|---|---|
| Java only | `mvn -B clean verify` | 0 | surefire 436 (0/0/0), failsafe 2 (0/0/0) | returncode 0, oom_kill_delta 0 |
| Native | `mvn -B clean verify -Pnative` (`SIYOLLVM_CLANG`: clang 19.1.7) | 0 | surefire 948 (0/0/0) in 31 suites, failsafe 2 (0/0/0) | returncode 0, oom_kill_delta 0 |
| Gate requires clang | `scripts/check-native-gate-requires-clang.sh` | 0 | — | — |

Native suites relevant to F6:

| Suite | Tests | Time |
|---|---|---|
| NativeCorpusTest | 124 | 59.7 s |
| FloatOptLevelsNativeTest | 69 | 28.9 s |
| GcStressNativeTest | 169 | 86.3 s |
| ModulesNativeTest | 18 | — |

The ledger, memory and indexing suites are unchanged and passing.

`reports-summary.json` is a programmatic aggregate of each gate's Surefire and Failsafe XML.

Other F6 evidence:

| Path | Contents |
|---|---|
| `../probe-matrix.md` and `../probes/` | the reference's behaviour for every float construct |
| `../red/` | the RED runs, before float support |
| `../tostring-diff/` | differential test of `Double.toString` against the JVM |
