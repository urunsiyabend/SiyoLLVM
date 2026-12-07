# SiyoLLVM roadmap — useful native toolchain milestone

Goal: `docs/DEVELOPMENT_GOAL.md`. Design: `docs/superpowers/specs/2026-11-07-native-toolchain-design.md`.
Branch: `development/native-toolchain` (never merged to main under this mandate).
Evidence: `docs/evidence/<feature>/`.

Status legend: `done` (tested, reviewed, pushed, CI green at that head),
`in progress`, `planned`, `blocked`.

| # | Feature | Depends on | Status | Commit | Evidence |
|---|---|---|---|---|---|
| F0 | Spec, roadmap, oracle script, PR for CI | — | done | 62218e8, 0d5903f | PR #1; CI run 42307548296 green at 0d5903f |
| F1 | C runtime linked by clang; appendable WTF-8 strings; string builtins | F0 | done | 90f3129..8d9af60, pushed at 2774fc7 | `docs/evidence/f1-strings/`; CI run 42328908151 green at 2774fc7 |
| F2 | `any` values; exceptions: try/catch/throw, try expressions, catchable runtime errors | F1 | done | de865b5..0c1c449, pushed at 4f934b2 | `docs/evidence/f2-exceptions/`; CI run 42333036738 green at 4f934b2 |
| F3a | Arrays, `for … in`, `range`, `split`, `s[i]` | F2 | done | 1d0e5ae..2e5c8dd, pushed at 1abd7b0 | `docs/evidence/f3a-arrays/`; CI run 42336285628 green at 1abd7b0 |
| F3b | Structs, `impl` methods, enums | F3a | done | ff55202..6c609fa, pushed at 175e760 | `docs/evidence/f3b-structs/`; CI run 42338248852 green at 175e760 |
| F3c | Maps (insertion-ordered) | F3a | done | e8b52be..2018ca3, pushed at 552d5ba | `docs/evidence/f3c-maps/`; CI run 42340020516 green at 552d5ba |
| F4 | User modules; native `std/io`, `std/os`, `std/strings` | F3a–c | done | edafc1a..b0cce71, pushed at 242c7ac | `docs/evidence/f4-modules/`; CI run 42343930723 green at 242c7ac |
| F5 | `projects/ledger` application + independent oracles | F4 | done | 134bd0d..9f0ecf3, pushed at c317efb | `docs/evidence/f5-ledger/`; CI run 42346474485 green at c317efb; fresh clone gates green (`docs/evidence/milestone/`) |
| F6 | `float` (Java `double`): literals, arithmetic, comparison, conversions, `Double.toString`, any/maps/containers, `std/math` exact subset (plan `docs/superpowers/plans/2026-12-07-f6-float.md`) | R3 | done | 4836e7f..c57f7a1, pushed at a990414; CI run 47797391536 green; fresh clone green | `docs/evidence/f6-float/` (probe matrix, RED cases); `FloatOptLevelsNativeTest` (-O0/-O1/-O2) |
| F7 | Sum types and `match` / if-expressions (plan `docs/superpowers/plans/2026-12-07-f7-sum-types-match.md`) | F6 | in progress | | `docs/evidence/f7-sum/` |
| — | lambdas, sets | after F7 | planned | | |

## Runtime readiness (goal: `docs/RUNTIME_READINESS_GOAL.md`, renewed 2026-11-25)

| # | Feature | Depends on | Status | Commit | Evidence |
|---|---|---|---|---|---|
| R1 | Memory reclamation: non-moving mark-sweep collector (spec `docs/superpowers/specs/2026-11-25-memory-reclamation-design.md`) | F5 | done | a984cbc..e231e8e, pushed at f61099c; CI run 45564871470 green; fresh clone green | `docs/evidence/r1-gc/` (RED suite, collector, ledger ×1/×3/×10 against the oracle) |
| R2 | Typing gaps met by applications: cross-module array element types, struct values via map-field locals | R1 | done | a8d52b1..e89ce49, pushed at 60b785f; CI run 45573214389 green; fresh clone green | `docs/evidence/r2-typing/` (probe matrix, RED log, probes, ledger ×1/×10 against the oracle) |
| R3 | Scalability: linear non-ASCII UTF-16 indexing (offset index cache); ledger merge sort over distinct keys (plan `docs/superpowers/plans/2026-12-07-r3-scalability.md`; a native `sort` builtin is deferred: the reference's needs lambdas) | R1 | done | 89cb29b..39028c1, pushed at 4f1c358; CI run 47781244112 green; fresh clone green | `docs/evidence/r3-scalability/` (RED suite, indexing wall time old vs new, ledger sorting old vs new against the oracle) |

Historical baseline (supervisor acceptance, 2026-11-25, automation evidence `acceptance-20261125/`; not re-measured here):
the ledger at 313 141 / 939 355 / 3 131 104 input bytes peaked at 28 404 / 81 620 / 268 416 KiB RSS (never-free).
Final R1 runtime (measured at 6a889ec, `docs/evidence/r1-gc/ledger/final-6a889ec/`): the same inputs peak at
7 580 / 9 440 / 20 376 KiB RSS (heap 4 927 / 6 634 / 16 188 KiB, 6 / 19 / 34 collections, 0.02 / 0.07 / 0.26 s), byte-identical to the Python oracle.

## Acceptance criteria

**F1** — `+` on strings with int/long/bool/string operands, `+=`,
interpolation, `toString`, `len`, `substring`, `indexOf`, `contains`,
`startsWith`, `endsWith`, `replace`, `trim`, `toUpper`, `toLower`,
`chr`, `ord`, `parseInt`, `parseLong`, `toLong`, `<`/`<=`/`>`/`>=` on strings
compile and match the JVM reference byte for byte (UTF-16 indexing, Unicode,
embedded NUL, `LC_ALL=C`), with oracle-generated corpus files. All v0.1 corpus
programs still pass. Out-of-range `substring` is a runtime error with the JVM
first line and exit 1 (catchable once F2 lands).

**F2** — `try`/`catch` (statement), `throw` of any accepted value, `error()`;
division by zero, string index errors and later bounds errors are catchable
with the JVM message; uncaught errors print the JVM first line and exit 1
after flushing stdout. Throw across function calls and out of nested loops.

**F3a–c** — `split` (returns `string[]`); arrays of every accepted type (including structs and nested
arrays), literal/index/index-assign with bounds errors, `push`, `pop`,
`removeAt`, `len`, `for x in arr`, `for i in range(a, b)`; structs with
literals, field read/write, `impl` methods, `toString`; enums; maps with
string and int keys in insertion order, index read/write, `has`, `keys`,
`for k in m`, `len`, `toString`. Aliasing (two names, one array), struct
field mutation through a parameter, and initialisation-order tests.

*Follow-up (from F1), addressed in R3:* on non-ASCII strings, `substring`,
`indexOf` and other index operations scanned the WTF-8 bytes from the start
of the string on every call, so a per-character loop over long non-ASCII
input was quadratic. R3 adds a cached UTF-16 offset index (see Known
limitations for what remains).

**F4** — `import "x"` / `import "dir/x"` / `as` aliases resolved like
`siyoc`; cross-module functions, globals, structs, enums and init order;
`std/io` file functions on real files (Unicode paths, missing file error
messages), `std/os.args()`/`exit()`, `std/strings` helpers used by the
application; `build` of a multi-file program from any working directory.

**F5** — `projects/ledger` builds with `bin/siyollvm build` from a fresh clone
(no SiyoCompiler checkout, no JVM in the executable), passes its fixtures
against both oracles, and is part of the native gate.

## Milestone status and remaining limitations

The milestone application is `projects/ledger` (F5). This section lists what the toolchain still does not do
after it; F5's status is in the table above.

- **Memory: collector with remaining limits.** The runtime has a conservative, non-moving mark-sweep
  collector (R1), so unreachable strings, arrays, structs and maps are freed, cycles included. On the ledger
  (`projects/ledger/README.md`, "Resource use"; `docs/evidence/r1-gc/ledger/`), 313 KB / 939 KB / 3.1 MB of
  input peak at 7.3 / 9.4 / 19.9 MB RSS with output identical to the Python oracle. The never-free runtime
  peaked at 28 / 82 / 268 MB. Remaining limits:
  - Live data stays in memory. An input read whole by `readLines` (or `readFile`) stays live while it is
    referenced, so the ledger's peak still grows with its input, at about 4.6 bytes per input byte.
  - Conservative scanning can retain some garbage that a word merely appears to reference.
  - Collections are stop-the-world pauses.
  - The collector is single-threaded, like the programs it serves.
- **Floats (F6):** `float` is Java's `double` with the reference's semantics (docs/SUBSET.md, "Floats").
  Limitations: `std/math.pow` is rejected (the reference's `StrictMath.pow` is fdlibm, not reproducible bit
  for bit from the C library); float literals are only `digits.digits` (no exponent, `.5`, suffix or hex form;
  `parseFloat` takes those), as in the reference; widening from int/long is uneven, as in the reference
  (declarations, local-function arguments, returns, fields, elements and compound assignment widen; a plain
  assignment after declaration and arguments to another module's functions, `std/math` included, do not);
  there is no long → float or float → long builtin; a null `any` read as a float gives an NPE without the
  JVM's helpful `because …` text; `push` of a float needs an array whose element type is statically known
  to be float or `any` (a field of a struct in an inferred `mut` local or of an element of an inferred
  struct array is not followed; workaround `imut xs: float[] = s.xs; push(xs, 2.5)`, same array, or declare
  the local's type).
- **Not in the subset:** sum types and `match`; lambdas and closures (so no `sort`, `map`, `filter`,
  `reduce`, `forEach`; the ledger hand-writes a merge sort); sets; interfaces, actors, generic functions,
  `scope`/`spawn`/`send`; `import java` and every other Java interop; most of the std library beyond `std/io`,
  `std/os` and `std/strings` (docs/SUBSET.md, "Rejected").
- **Typing gaps met by the application** (R2): array elements returned from another module, map keys and
  the fields of a struct read through a map local inferred from a field are still `any` to the binder, but
  their use sites the reference runs are accepted with the JVM's checked casts (string-builtin arguments,
  `len`, `for … in`, arithmetic and ordering beside an int or long, field arithmetic). Still rejected because
  the reference cannot run them: a method call on a struct read from an `any` (`No matching method` at run
  time), `<` between a string and an `any` and `+=` on an `any` local (`VerifyError`), and `any op any` or a
  member/index directly on an `any` (bind errors). The ledger keeps two such workarounds: a declared struct
  type on a value read through a map local inferred from a field, and reading the account map through the
  field where two `any` fields are added (docs/SUBSET.md, "Accepted" and "Rejected").
- **Error message deviations:** some `NullPointerException` messages lack the JVM's helpful `because …` text (see
  docs/SUBSET.md, Deviations); uncaught exceptions print no stack trace. The Deviations table lists further
  deviations (e.g. `toUpper`/`toLower` Unicode tables).
- **Stack overflow cannot be caught:** it ends the program as an uncaught error, on a fixed 16 MiB program
  stack.
- **No native sort:** the reference's `sort` builtin takes a lambda, and lambdas are not in the subset, so
  no `sort` builtin is provided and programs hand-write their sorts. Since R3 the ledger uses a stable
  bottom-up merge sort over its distinct accounts and categories (O(n log n) comparisons). At 40 000 distinct
  accounts the old insertion sort took 17.66 s and the merge sort 1.17 s (about 0.85 s on repeated runs);
  the merge sort alone takes 1.95 s at 80 000 (1.92 s repeated);
  `docs/evidence/r3-scalability/sorting/`.
- **`strings.repeat` allocation:** while R1's RED suite was being written, 200 calls of
  `strings.repeat("x", 10000)` allocated about 69 MB under the never-free runtime. That was a single
  observation and was not analysed. With the collector this garbage is reclaimed, but the allocation volume
  is not yet characterised (R3, optional).
- **UTF-16 offset index cache limits:** since R3, index operations on a non-ASCII string of at least 64
  units use a cached index of every 64th unit's byte offset, so a per-character loop is linear
  (`docs/evidence/r3-scalability/scaling/`). The cache is a 64-slot direct-mapped table keyed by the
  string's header. It is emptied at every collection, so a loop pays one rebuild up to its current position
  after each collection (O(1) amortized per operation at the default trigger); under `SIYO_GC_STRESS=1` (a
  collection on every allocation) indexing is quadratic again. Two long strings whose headers hash to the
  same slot and are indexed alternately evict each other and rebuild on every operation. In every case an
  operation walks no more than it did before the index. Non-ASCII strings shorter than 64 UTF-16 units bypass
  the index and each lookup walks from the start, bounded by 64 units per lookup; most of the ledger's CSV
  lines are such strings (longer ones use the index), so that cost is linear in rows.
- **Platform:** Linux with glibc, tested on x86_64 with clang 19 (CI ubuntu-24.04 and local 19.1.7); aarch64 and clang 15–18 are intended but untested (the code requires clang ≥ 15 for opaque pointers); no Windows or macOS.
- **Single-threaded:** programs run on one program thread; no concurrency primitives.

## Known limitations (current)

See `docs/SUBSET.md`. Updated as features land.

## Incidents

- 2026-11-07: two controller sessions were OOM-killed (4 GiB scope) by the
  native `concat_loop` test running against the pre-buffer runtime, which
  copied on every concatenation (~3.6 GB RSS). Fixed by appendable string
  buffers (8ece096; peak RSS 7.8 MB). Since then all Maven, oracle and native
  runs go through the automation's 768 MiB bounded wrapper
  (the automation's BOUNDED.md).

## Continuity notes

- Status (2026-12-07): F6 published. F7 sum types + match in progress: plan
  `docs/superpowers/plans/2026-12-07-f7-sum-types-match.md`; ledger `.superpowers/sdd/2026-12-07-f7-sum-types-match/progress.md`.
- Local clang 19 is provided in `$SIYOLLVM_CLANG`. `mvn` on this host is a memory-bounded wrapper; run other
  probes through `python3 ~/.hermes/automation/siyollvm/bounded.py -- CMD`.
- SDD ledgers live in `.superpowers/sdd/<plan>/progress.md` (git-ignored).
- Reference oracle: `scripts/reference-oracle.sh build` then `run <case.siyo>`.
