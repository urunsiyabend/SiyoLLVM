# R3 Task 3 — ledger sorting over distinct keys, insertion sort vs merge sort

Date: 2026-12-07. Host: this machine (Linux 7.0.0, x86_64), clang `$SIYOLLVM_CLANG` (siyo-llvm-19).

## What was run

- **Executables.** Both built with `bin/siyollvm build … -o …` (bounded) from the jar packaged at
  HEAD 9415b69 plus the merge sort (the compiler and runtime are the same for both):
  - **old**: `projects/ledger/src` at 9415b69 (`git archive`), the insertion sorts;
  - **new**: `projects/ledger/src` at 3224e6b, the merge sort.

  Hashes in `executables.sha256`.
- **Inputs.** `gen.py K input.csv` (fixed seed per K, standard library only; inputs are not committed,
  their hashes are in `runs/kK/input.sha256`; re-running `gen.py 20000` gave the same hash). K distinct
  account names and K/2 distinct category names, built from ASCII, Turkish, CJK, fullwidth, U+E000 and
  emoji (surrogate-pair) prefixes and a pseudo-random suffix, rows in shuffled order. Amounts come from 8
  values, so almost every category ties with others on net and is ordered by name. One row in a hundred
  has an invalid amount, so every run exits 3 and an account or category whose rows were all rejected
  does not appear.
- **Runs.** `measure.sh REPO SCRATCH OLD NEW OUTDIR K...` (with `OLD_SKIP=80000`) runs, per K, the new
  native ledger, the Python oracle (`python3 -I projects/ledger/oracle/ledger.py`) and the old native
  ledger, each through `run.sh` (copied from `docs/evidence/r1-gc/ledger/`): one
  `bounded.py -- sh -c 'exec env LC_ALL=C SIYO_RT_STATS=1 /usr/bin/time -v -o time.txt CMD input.csv out.txt'`
  per run, in its own directory with its own copy of the input. `compare.py` (copied from the same
  place) compares a native run with the oracle byte for byte: exit code, stdout, stderr minus the native
  `siyo-rt:` stats line, and the report `out.txt`.
- **Evidence.** Driver output is `measure.out`. `runs/kK/{new,old,oracle}/` hold stdout, stderr, exit,
  `time.txt` (time -v), `receipt.json` and `bounded.txt`; `runs/kK/compare-*.json` the comparisons. The
  reports themselves (up to a few MB) are not kept; their equality is in the comparisons. Every receipt
  shows child return code 3 (rows rejected, so bounded.py prints `accepted=False`) and
  `oom_kill_delta` 0; the five generator runs are `accepted=True`.
- **Old skipped at 80 000.** Its projection from 20 000 (4.07 s × 4² ≈ 65 s) exceeds 60 s.

## Results

Single runs: wall time is time -v's elapsed time (10 ms resolution), one run each. Repeated runs of the new
executable at 20 000, 40 000 and 80 000 are in `repeat-runs/`.

| K (distinct accounts generated) | input bytes | accounts / categories in report | old wall | new wall | oracle wall | new = oracle | old = oracle | new peak RSS (KiB) |
|---|---|---|---|---|---|---|---|---|
| 1 000 | 68 081 | 990 / 499 | 0.02 s | 0.01 s | 0.02 s | yes | yes | 7 992 |
| 5 000 | 344 955 | 4 953 / 2 493 | 0.22 s | 0.06 s | 0.07 s | yes | yes | 12 416 |
| 20 000 | 1 397 015 | 19 816 / 9 967 | 4.07 s | 0.37 s | 0.25 s | yes | yes | 32 576 |
| 40 000 | 2 801 613 | 39 634 / 19 937 | 17.66 s | 1.17 s | 0.56 s | yes | yes | 65 396 |
| 80 000 | 5 617 116 | 79 287 / 39 866 | skipped (≈ 65 s projected) | 1.95 s | 1.07 s | yes | — | 130 228 |

"yes" means exit code (3 = 3), stdout, stderr (stats line excluded) and report are all byte-identical.
At 20 000, 9 953 of the 9 967 categories share their net with at least one other category (112 distinct
nets), so the name tie-break decides almost the whole category order; 19 058 of the 19 816 accounts
have non-ASCII names and 6 769 contain a supplementary character.

## Checks

- **Same order.** At every K both executables produce the oracle's report, so old and new sort
  identically; the 27 ledger cases are unchanged against the committed JVM expectations and the Python
  oracle (LedgerAppNativeTest, LedgerOracleNativeTest), and `projects/ledger/tools/oracle-jvm.sh` re-run on
  a scratch copy with the new sources reproduced every committed `expected.*` byte for byte.
- **Old.** Each doubling of K costs about 4× the wall time from 5 000 on (0.22 → 4.07 → 17.66 s), the
  insertion sort's quadratic number of comparisons.
- **New.** Wall time grows far more slowly. Three repeated runs each (`repeat-runs/`) give x2.3 from
  20 000 to 40 000 (0.37 to 0.85 s) and x2.26 from 40 000 to 80 000 (to 1.92 s); the single runs in the
  table above (x3.2 and x1.7) were noise. The work counters double exactly per doubling
  (`index_scan_units` x2.01) and `collections` stay flat (31, 32, 33). At 20 000 and 40 000 the new
  sort is 11x and 15x faster than the old one (single runs). The remaining time is parsing, aggregation
  and the report, which both versions share; `collections` and `index_scan_units` are the same for both,
  and `heap_peak_kb` differs by up to 225 KiB (at 5 000: 7 677 old, 7 902 new; about 1 KiB from 20 000 on in
  the single runs, up to 8 KiB between runs), the merge sort's second buffer.
