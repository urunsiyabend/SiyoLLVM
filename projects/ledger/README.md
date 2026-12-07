# ledger

`ledger` reconciles a CSV file of bank transactions into a per-account and per-category report. It is
SiyoLLVM's milestone application: a multi-module Siyo program that SiyoLLVM compiles to a native executable,
checked case by case against committed expectations produced by the JVM reference (`siyoc run`, via
`tools/oracle-jvm.sh`) on the same sources.

The behaviour contract is [FORMAT.md](FORMAT.md).

## Usage

```
ledger <transactions.csv> <report.txt>
```

The program writes the report to `<report.txt>` and prints a three-line summary. The exit status is:

- 0 when every row was accepted;
- 3 when some rows were rejected (the report is still written);
- 2 on an error: wrong argument count, unreadable input, bad header or unwritable report. Errors write one
  line to stderr, nothing to stdout, and no report.

## Build

From the repository root, after `mvn package`:

```sh
bin/siyollvm build projects/ledger/src/main.siyo -o ledger
./ledger transactions.csv report.txt
```

The same sources run on the JVM reference: `java -jar siyo-compiler-0.9.0.jar run projects/ledger/src/main.siyo …`.

## Modules

| File | Role |
|---|---|
| `src/main.siyo` | arguments, reading, header check, orchestration, errors and exit status |
| `src/csv.siyo` | splitting one line into fields (quoted and unquoted), `Split` |
| `src/model.siyo` | `Transaction`, row validation in FORMAT.md's order, amount parsing into cents |
| `src/ledger.siyo` | `Book`, `Account`, `Category`: aggregation into maps of structs |
| `src/report.siyo` | money format, sorting (merge sort), padding, the report text |

## Tests

Each directory in `tests/` is a case: `args` (one argument per line), `files/` (inputs, copied into a fresh
run directory) and the expectations `expected.stdout`, `expected.stderr`, `expected.exit` and, when the run
writes the report, `expected.report`.

- `tools/oracle-jvm.sh [case...]` regenerates the expectations with the JVM reference, running each case from
  a scratch copy (build the reference first with `scripts/reference-oracle.sh build`). Review the diff before
  committing.
- `tools/gen_large.py` regenerates `tests/large/files/large.csv` (fixed seed, standard library only).
- `LedgerAppNativeTest` (`mvn -B verify -Pnative`) builds the application natively once and runs every case
  under `LC_ALL=C`, comparing stdout, stderr, exit status and the report byte for byte; for a case without
  `expected.report` it checks that no report was written (a report path the case provides as a directory must
  stay a directory).
- `LedgerOracleNativeTest` runs the independent Python oracle (`oracle/ledger.py`, written from FORMAT.md only)
  on every case and compares it with the same expectations.

## Limits

- Amounts are `long` cents; at most 10 integer digits per amount (FORMAT.md). Sums are not checked for
  overflow; the contract's inputs stay far below it.
- Sorting is a stable bottom-up merge sort over the distinct account and category names, hand-written in
  `src/report.siyo` (the `sort` builtin takes a lambda, which is not in the subset): O(n log n) comparisons
  for n distinct names. It replaced an insertion sort, quadratic in distinct names, in R3: with 40 000
  distinct accounts the old sort took 17.66 s and the merge sort 1.17 s (about 0.85 s on repeated runs), and 80 000 take 1.95 s (1.92 s repeated), every
  output byte-identical to the Python oracle
  ([docs/evidence/r3-scalability/sorting/](../../docs/evidence/r3-scalability/sorting/README.md)).
- `readLines` reads the whole input, and the lines stay live until the run ends, so peak memory still grows
  with the input. Since the R1 collector, growth is about 4.6 bytes of RSS per additional input byte. The
  never-free runtime grew by about 87 bytes per input byte. See Resource use.
- Subset workarounds, each noted in the source. Since R2, elements of arrays returned from another module,
  map keys and the fields of structs read from a map are used directly (the JVM's checked casts apply).
  What remains is what the reference itself cannot run: a struct read through a map local inferred from a
  struct field is declared with its struct type (`imut account: Account = accounts[k]`; a member of a plain
  `any` is a bind error on the reference), and the report reads accounts through `book.accounts` where it
  adds two of their fields (`credits + debits` on two `any`s is a bind error on the reference;
  docs/SUBSET.md). The `sort` builtin (which takes a lambda) is replaced by a hand-written sort.

## Resource use

### With the collector (R1 final runtime, measured 2026-11-25 at 6a889ec)

Each run was bounded (768 MiB, no swap) under `LC_ALL=C` and `/usr/bin/time -v`, with `SIYO_RT_STATS=1`.
The inputs were built as in the supervisor acceptance: the header of `large.csv`, then its data lines repeated
N times. The independent Python oracle ran on the same input. For every size, exit code, stdout, stderr (the
native `siyo-rt:` line excluded) and report were byte-identical. Raw outputs, receipts and scripts are in
[docs/evidence/r1-gc/ledger/](../../docs/evidence/r1-gc/ledger/README.md) (`final-6a889ec/`).

| Input | bytes | native peak RSS | heap_peak_kb | collections | native wall | Python oracle RSS / wall | Exit |
|---|---|---|---|---|---|---|---|
| large ×1 | 313 141 | 7 580 KB | 4 927 | 6 | 0.02 s | 17 832 KB / 0.04 s | 3 |
| large ×3 | 939 355 | 9 440 KB | 6 634 | 19 | 0.07 s | 26 436 KB / 0.11 s | 3 |
| large ×10 | 3 131 104 | 20 376 KB | 16 188 | 34 | 0.26 s | 56 288 KB / 0.33 s | 3 |

Earlier measurement, HEAD c66bc5b, before medium size classes (7 344 / 9 372 / 19 948 KB, heap_peak_kb
4 927 / 6 637 / 16 186, same collections and wall times): see the evidence README.

The remaining growth is the input itself: `readLines` keeps every line reachable for the whole run. At ×1,
the same program linked with the pre-collector runtime ran in 0.04 s at 28 MB, and with the collector (measured at c66bc5b) in
0.02 to 0.03 s at 7 MB (5 runs each, 10 ms resolution).

The historical figures below come from the never-free runtime. They are kept for comparison and were not
re-measured. The supervisor acceptance of 2026-11-25 (automation evidence `acceptance-20261125/`) measured
28 404 / 81 620 / 268 416 KB for ×1 / ×3 / ×10.

### Historical: never-free runtime (2026-11-07)

Measured on 2026-11-07 (x86_64, glibc, clang 19 via `SIYOLLVM_CLANG`), each run in a scratch copy of the input,
inside the automation's bounded scope (768 MiB, no swap), with `/usr/bin/time -v`. "large" is
`tests/large/files/large.csv` (5 601 lines, 313 141 bytes); "large ×10" is its header plus its 5 600 data lines
ten times (56 001 lines, 3 131 104 bytes; generated in scratch, not committed).

| Input | Program | Peak RSS | Wall time | Exit |
|---|---|---|---|---|
| large | native `ledger` | 28 404 KB | 0.04 s | 3 |
| large | JVM reference (`siyoc run`) | 67 060 KB | 0.18 s | 3 |
| large ×10 | native `ledger` | 268 468 KB | 0.40 s | 3 |
| large ×10 | JVM reference (`siyoc run`) | 100 840 KB | 0.34 s | 3 |

Exit 3 is expected (the inputs have rejected rows). For each input the native and JVM stdout and reports are
byte-identical, and the native report on large equals `tests/large/expected.report`. Native peak RSS grows
roughly linearly with the input (×9.5 for ×10 input) because nothing was freed then; the JVM's RSS grows far less
(67 → 101 MB). Commands (from the repository root `$REPO`; `$S` is a scratch
directory holding copies of `large.csv` in `native/` and `jvm/`):

```sh
bin/siyollvm build projects/ledger/src/main.siyo -o $S/ledger
cd $S/native && env -u LANG LC_ALL=C /usr/bin/time -v ../ledger large.csv out.txt
cd $S/jvm && env -u LANG LC_ALL=C /usr/bin/time -v \
    java -jar ~/.cache/siyollvm-oracle/siyoc-02c2262/target/siyo-compiler-0.9.0.jar \
    run "$REPO/projects/ledger/src/main.siyo" large.csv out.txt
# large ×10:
{ cat large.csv; for i in 2 3 4 5 6 7 8 9 10; do tail -n +2 large.csv; done; } > large10.csv
```

On the measuring host each command ran inside a 768 MiB bounded scope. The `/usr/bin/time -v` outputs and the
bounded receipts (child return code 3, `oom_kill_delta` 0) are in
[docs/evidence/f5-ledger/resources/](../../docs/evidence/f5-ledger/resources/README.md).
