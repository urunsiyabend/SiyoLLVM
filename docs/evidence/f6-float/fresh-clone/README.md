# F6: gates on a fresh remote clone

I cloned `development/native-toolchain` from https://github.com/urunsiyabend/SiyoLLVM.git into an empty scratch
directory with no SiyoCompiler checkout beside it. The clone is at
`a9904140393c7222daea31e4e6a1671cdaefc583`, the pushed F6 head. Both gates ran inside the clone through the host's
bounded Maven wrapper.

| Gate | Exit | Surefire | Failsafe | Bounded receipt |
|---|---|---|---|---|
| `mvn -B verify` | 0 | 436 (0 failures, 0 errors, 0 skipped) | 2 (0/0/0) | returncode 0, oom_kill_delta 0 |
| `mvn -B verify -Pnative` | 0 | 948 (0 failures, 0 errors, 0 skipped) | 2 (0/0/0) | returncode 0, oom_kill_delta 0 |

CI on the exact head `a990414` is run 47797391536. Both of its jobs passed: "Java tests (no LLVM)" and "Native gate
(clang 19)". Its log shows these suites, each with 0 skipped (`../final-gates/ci-47797391536-test-lines.txt`):

| Suite | Tests |
|---|---|
| FloatOptLevelsNativeTest | 69 |
| GcStressNativeTest | 169 |
| NativeCorpusTest | 124 |
| ModulesNativeTest | 18 |
