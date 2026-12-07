# R3: gates on a fresh remote clone

I cloned with `git clone --branch development/native-toolchain https://github.com/urunsiyabend/SiyoLLVM.git`
into an empty scratch directory that had no SiyoCompiler checkout beside it. The clone is at
`4f1c358438feae92ba97f76e7c50adcbe6473966`, which is the pushed R3 head. Both gates ran inside the clone
through the host's bounded Maven wrapper.

| Gate | Exit | Surefire | Failsafe | Bounded receipt |
|---|---|---|---|---|
| `mvn -B verify` | 0 | 393 (0 failures, 0 errors, 0 skipped) | 2 (0/0/0) | returncode 0, oom_kill_delta 0 |
| `mvn -B verify -Pnative` | 0 | 790 (0 failures, 0 errors, 0 skipped) | 2 (0/0/0) | returncode 0, oom_kill_delta 0 |

CI on the exact head `4f1c358` is run 47781244112. Both jobs passed: "Java tests (no LLVM)" and "Native gate
(clang 19)". Its log shows these suites, each with 0 skipped (full lines in
`../final-gates/ci-47781244112-test-lines.txt`):

| Suite | Tests |
|---|---|
| IndexScalingNativeTest | 4 |
| RuntimeStringIndexNativeTest | 2 |
| GcStressNativeTest | 146 |
| NativeCorpusTest | 102 |
| LedgerAppNativeTest | 27 |
| LedgerOracleNativeTest | 27 |
