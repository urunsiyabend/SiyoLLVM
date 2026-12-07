# F6 Task 1 RED log

- Date: 2026-12-07 (run started 2026-12-07T11:56:09+03:00)
- HEAD: e775ceef095892d1c033b428122225eafa664c21 (the new cases uncommitted on top; committed as "test: float probe matrix and RED cases")
- Command (bounded Maven wrapper, `command -v mvn` = /home/urunsiyabend/.hermes/automation/siyollvm/bin/mvn,
  `SIYOLLVM_CLANG=$HOME/.local/share/dev-toolchains/siyo-llvm-19/bin/clang`):

      mvn -Pnative test -Dtest='NativeCorpusTest,ModulesNativeTest' -Dsurefire.failIfNoSpecifiedTests=false

- Result: pre-implementation RED. BUILD FAILURE, exit 1 (bounded receipt
  returncode 1, oom_kill_delta 0). NativeCorpusTest: 19 failures, exactly the
  19 new corpus cases (float_any_exceptions, float_any_maps, float_any_nulls,
  float_any_uncaught_cast, float_any_uncaught_field, float_any_uncaught_map,
  float_any_uncaught_nan, float_any_uncaught_throw, float_any_uncaught_unbox,
  float_any_values, float_conv_parsefloat, float_conv_toint, float_core_arith,
  float_core_compare, float_core_functions, float_core_literals,
  float_core_print, float_math_std, float_tostring_values).
  ModulesNativeTest: 1 failure, the new modules_float. Every failure is a
  compile-time rejection by SiyoLLVM (`[llvm] float values are not supported`,
  `conversions from int/long to float are not supported`, `the builtin
  parseFloat() is not supported`, `Module 'std/math' not found`); no
  pre-existing case failed.
- Log: `native-corpus-modules-red.log`.
