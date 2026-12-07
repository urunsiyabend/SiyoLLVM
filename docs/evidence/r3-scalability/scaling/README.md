# R3 Task 2 — indexing wall time before and after the UTF-16 offset index

Date: 2026-12-07. Tree: HEAD `80833161861af2e5d6cecc53490192e74c3c699e` (Task 1, RED) plus the Task 2 runtime (the
offset index in `src/main/resources/siyollvm/runtime/siyo_rt.c`), committed as d7ac535, just before this
directory. Host: this machine, clang `$SIYOLLVM_CLANG` (siyo-llvm-19).

## What was run

- **IR.** Each workload's IR (`src/test/resources/indexing/<name>/main.siyo`) as emitted by
  `IndexScalingNativeTest` (`target/tmp/indexing/<name>/<name>.ll`), copied to scratch. The
  same IR is linked with both runtimes.
- **Old runtime.** `git show 53a0d4d:src/main/resources/siyollvm/runtime/siyo_rt.{c,h}` (the
  pre-index runtime, which already has the `index_scan_units` counter). **New runtime:** the Task 2
  tree. Both linked exactly as `Clang.compile` does (`scripts/build.sh`: `-O1
  -fverify-intermediate-code -w -x ir … -x c -std=c11 siyo_rt.c -pthread`). Input hashes are in
  `scripts/inputs.sha256`.
- **Runs.** `scripts/measure.sh` runs every workload at N = 5000, 20000, 80000 and 320000. Each run
  is one `bounded.py -- python3 scripts/timed.py EXE N OUT`, which runs EXE with `LC_ALL=C
  SIYO_RT_STATS=1` and reports the wall time of the child process, its exit code, `operations=`
  and `index_scan_units`. The old runtime is skipped at an N where its quadratic projection from
  the previous N (`wall * (N / N_prev)^2`) exceeds 60 s.
- **Evidence.** Driver output is in `measure.out`. Each run's log (RESULT line plus BOUNDED lines)
  is in `runs/`, and its bounded receipt is in `receipts/`. All 28 runs and both builds report
  `BOUNDED accepted=True`.

## Results

Wall time is in seconds, one run each. Units/op is `index_scan_units / operations`, rounded down.

| Workload | N | Operations | Old wall | New wall | Old units/op | New units/op |
|---|---|---|---|---|---|---|
| char_loop | 5000 | 5000 | 0.019 | 0.002 | 4999 | 63 |
| char_loop | 20000 | 20000 | 0.280 | 0.004 | 19999 | 63 |
| char_loop | 80000 | 80000 | 4.540 | 0.010 | 79999 | 64 |
| char_loop | 320000 | 320000 | skipped (projected > 60 s) | 0.034 | - | 66 |
| for_in_string | 5000 | 5004 | 0.019 | 0.002 | 5003 | 64 |
| for_in_string | 20000 | 20004 | 0.274 | 0.003 | 20003 | 64 |
| for_in_string | 80000 | 80004 | 4.545 | 0.010 | 80003 | 65 |
| for_in_string | 320000 | 320004 | skipped (projected > 60 s) | 0.035 | - | 66 |
| mixed | 5000 | 20045 | 0.084 | 0.004 | 5011 | 63 |
| mixed | 20000 | 80021 | 1.246 | 0.011 | 20005 | 63 |
| mixed | 80000 | 320037 | 19.432 | 0.031 | 80009 | 64 |
| mixed | 320000 | 1280045 | skipped (projected > 60 s) | 0.116 | - | 66 |
| substring_loop | 5000 | 5004 | 0.019 | 0.002 | 5003 | 64 |
| substring_loop | 20000 | 20004 | 0.263 | 0.005 | 20003 | 64 |
| substring_loop | 80000 | 80004 | 4.160 | 0.010 | 80003 | 65 |
| substring_loop | 320000 | 320004 | skipped (projected > 60 s) | 0.033 | - | 66 |

## Checks

- At every N both runtimes ran, the old and new stdout are byte-identical (12 pairs).
- At N = 5000 and 20000, the new runtime's stdout equals the JVM reference's
  `expected-<N>.stdout` (8 cases).
- **Old runtime.** It walks about `len(s)` units per operation, so each 4x increase in N costs
  about 15 to 16 times the wall time.
- **New runtime.** It walks about 64 units per operation (two lookups, each about K/2 = 32 on
  average) at every N, and its wall time grows linearly. At 80000 it is 416 to 627 times faster (4.16/0.010 s for substring_loop up to 19.432/0.031 s for mixed).
- **Large N.** The small rise to 66 units/op at N = 320000 comes from collections. The index is
  emptied at every collection, which can fall during the loop at these sizes (4 MiB trigger), and
  is rebuilt up to the current position. Each collection needs at least max(4 MiB, live bytes)
  of allocation since the previous one. Live bytes include the string itself, and every operation
  allocates its result. So the rebuilding costs O(1) amortized per operation, whatever N is.

## Remaining limits of the index cache

- The cache is a 64-slot direct-mapped table keyed by the string's header address.
- It is emptied at every collection, so a loop pays one rebuild up to its current position after each
  collection (O(1) amortized per operation at the default trigger, see Large N above).
- Under `SIYO_GC_STRESS=1` (a collection on every allocation) the cache is emptied before almost every
  operation, and indexing is quadratic again, as before the index.
- Two long strings whose headers hash to the same slot, indexed alternately, evict each other, and every
  operation rebuilds from unit 0.
- A rebuild walks exactly the units a lookup walked before the index existed, so no case is worse than
  without it. None of these cases was measured here.
