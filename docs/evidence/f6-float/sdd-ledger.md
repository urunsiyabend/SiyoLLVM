# SDD ledger — plan: docs/superpowers/plans/2026-12-07-f6-float.md
Goal/acceptance: plan's first section

## Preflight scan
| Pair / task | Produces vs consumes | Finding |
|---|---|---|
| T1→T2/T3 | probe matrix + RED cases consumed by T2 (core) and T3 (conversions, std/math) | split RED cases by area so T2 can go green on its part; T3 cases may stay red until T3 (no push in between) |
| T2 self | Double.toString exactness is the riskiest piece; oracle-generated value corpus is the gate | consistent |
| T3 self | opt-level test needs a compile path with -O0/-O2 (test-only) | consistent |
Ruling: std/math.pow rejected (StrictMath fdlibm not reproducible from libc bit-exactly) — cost if wrong: one function unavailable, documented
Ruling: float boxes use new tag SIYO_TAG_DOUBLE with Double.equals semantics (bits after NaN canonicalisation) — Java reference semantics
Task 1: implementer DONE at 4836e7f: 80 probes / 48-row matrix; 19 corpus + modules_float RED (all rejected today); float_tostring_values 6321 doubles
Ruling: comparisons follow the oracle, not the plan text: `>`/`>=` are TRUE with NaN (reference DCMPG) → fcmp ugt/uge; `<`,`<=`,`==` ordered false; `!=` une — plan architecture line superseded — cost if wrong: none vs reference
Task 1 notes for Task 2/3: typeName(float)=""; any equality Double.equals (NaN==NaN, 0.0≠-0.0, Double≠Integer/Long keys); unbox any→float via Number.doubleValue (int/long box converts; String CCE names java.lang.Number; null NPE names Number.doubleValue()); parseFloat Java grammar, invalid→0.0, parseFloat(null) NPE; toInt saturating NaN→0; widening uneven (f = 7 after decl is bind error; cross-module args don't widen); literals only digits.digits; stays rejected: float into any assign/return (VerifyError), toInt(any), push(int[],1.5), math.pow
Task 1: review approved (3 probes + 2 oracle regenerations byte-identical; generator deterministic)
Task 1: complete (commits e775cee..4836e7f) — not pushed (RED)
Task 2: implementer DONE cfa2469: core/any/tostring/modules_float + parseFloat green; red only float_conv_toint, float_math_std (Task 3); toString diff 2M doubles 0 mismatches; ~25 tests re-pointed from float-unsupported examples
Task 2: review Needs fixes (lost rejection coverage: typed catch vars, struct field reads) → fix round 1 682f8f3 (closure-typed rows; pop path comment; harness NULL checks — controller compile-checked harness warning-free); re-review: all addressed
Task 2: complete (commits 0061c08..682f8f3)
Task 2: note for Task 3: parseFloat already landed in cfa2469 (review, don't rewrite); assumes no setlocale
Task 3: implementer DONE 84e89e7 (conversions toInt fptosi.sat, std/math sqrt/floor/ceil/abs/min/max, pow rejected, FloatOptLevels 60, siyo_rt_fmod musl port fixes frem→libm link bug from Task 2) + f0ce1fb (docs); gates java 423, native 920 (3:54)
Task 3: review Needs fixes: (1) musl-derived siyo_rt_fmod lacks MIT copyright/permission notice; (2) no committed regression for fmod hard paths
Ruling: keep the musl-derived fmod (bit-exact, tested) and add musl's MIT notice above it in siyo_rt.c (travels with emitted runtimes) + THIRD_PARTY_NOTICES.md + README pointer — legal compliance; independent rewrite unnecessary — cost if wrong: none
Task 3: fix round 1/5 e11784d (musl MIT notice in siyo_rt.c + THIRD_PARTY_NOTICES.md + README pointer; float_core_rem oracle case 247 lines; controller verified suite counts +1); re-review: all addressed (oracle regen byte-identical)
Task 3: complete (commits bfb9346..e11784d)
NEXT: whole-feature review → fix wave → final gates → fresh clone → publish → CI
Final review: Important try int/float mix unverified + push rule doc + stale plan/comment; ONE fix wave 4854830 (31 try-mix shapes: reference runs most, native matched without emitter change, float_any_try_mix case; push rule extended via binder struct tables + float_core_push_declared; remaining limits documented)
Final wave re-review: all addressed; controller documented same-name struct last-wins (docs only)
Final gates at c57f7a11dfdbedd11cb1608abdfd1e664f46c4de: java 436+2, native 948+2 (FloatOptLevels 69, GcStress 169, corpus 124, modules 18; 0 skipped), requires-clang OK, receipts rc 0 / oom 0
Published: a990414 (remote verified), CI run 47797391536 success (Java + Native; F6 suites ran, 0 skipped); fresh remote clone gates green (436+2 / 948+2)
