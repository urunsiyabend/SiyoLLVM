# F7 — Sum types and `match` (incl. if-expressions) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

## Goal and acceptance (owner renewal, 2026-12-07)

**Goal.** Native support for the reference's existing sum types and `match` expressions, using the reference's syntax and semantics exactly. Behaviour is taken from the pinned JVM `siyoc run` 0.9.0, probed first. There is no redesign. In scope:
- **Sum type declarations:** `type T = A(int, string) | B | C(T)`, including payload-less, recursive and generic-erased forms where the reference supports them.
- **Variant construction:** bare (`Ok(5)`, `None`) and qualified (`Result.Ok(5)`).
- **`match` arms:** variant patterns with bindings and `_` slots, expression/value arms, the `_` default arm, and exhaustiveness as the binder enforces it.
- **`match` and `if` as expressions and as statements:** arms that `throw` or `return`, and branch evaluation order.
- **Sum values in every existing context:** printing and `toString` (`Ok(5)`, `None`); equality (type, variant and payload); use inside functions, modules, globals, `any`, arrays, maps, struct fields and exceptions (`throw`/`catch e: T`).

**Acceptance.**
- **RED-first regressions:** genuine failing cases first, with oracle-generated expectations.
- **Coverage.** The regressions cover:
  - every reachable variant shape, nested payloads, and recursive types;
  - branch side effects and evaluation order, so exactly one arm body runs;
  - null and nullable handling where the reference supports it;
  - same-named variants or types imported from modules (type identity);
  - payload and result representation through `any` and containers;
  - aliasing and mutation of payloads (structs and arrays held in payloads);
  - exceptions thrown from arms or carrying sum values;
  - mismatched or erased types, with checked casts matching the JVM.
- **Stress and optimisation.** GC stress over every new case: roots and payload lifetimes must hold through containers, modules and returns. Every new case also produces the same output at `-O0`, `-O1` and `-O2`.
- **No regressions.** All existing expectations stay unchanged.
- **Rejections.** Forms the reference fails on (VerifyError, run-time crash, bind error) are rejected with pinned diagnostics and documented limits.
- **Gates and publication.** Full final-tree gates, a fresh remote clone and exact-head CI.

**Architecture (subject to the probe).**
- **Value.** A sum value is a heap object `SiyoUnion` with a new tag. It holds a type-name string, a variant-name string, a payload count and payload values. Payload values are `any` values, as in the reference's `SiyoUnion` object. Payloads are traced by the collector.
- **Equality and printing.** These follow the reference's `SiyoUnion.equals` and `toString`, read from the snapshot at `upstream/siyocompiler/src/main/java/codeanalysis/SiyoUnion.java`.
- **Construction.** The emitter lowers `BoundUnionLiteralExpression` to a runtime constructor.
- **`match`.** The emitter lowers `BoundMatchExpression` to a chain of tests:
  - a variant pattern compares the variant identity, then binds the payload slots, converted with checked casts to their static types;
  - an expression arm compares with the reference's equality;
  - `_` matches anything.

  Each arm body is lowered as a block, and its value goes into a result slot of the match's static type. Arms that `throw` or `return` have no value.
- **If-expressions.** These are handled wherever the binder produces the same node.

**Tech Stack.** Java 21 (validator, emitter), C11 runtime with the R1 collector, JUnit 5, the JVM reference oracle.

## Global Constraints

- **Expected outputs** come only from `scripts/reference-oracle.sh`, run through `bounded.py`. They are never hand-edited.
- **Existing behaviour.** Existing int, long, float, string, map and GC behaviour stays unchanged, and every existing expectation still passes. Tests that used sum types or `match` as their "unsupported" example must keep their rejection intent: re-point them to a construct that is still unsupported.
- **Host rules.**
  - Plain `mvn` is the bounded 768 MiB wrapper.
  - Every other execution goes through `python3 ~/.hermes/automation/siyollvm/bounded.py --`, including `bin/siyollvm --help`, the oracle, clang and the built binaries.
  - Scratch files go under `$TMPDIR`. clang is `$SIYOLLVM_CLANG`.
- **Runtime hygiene.** The runtime stays warning-free, and `RuntimeIrTest` and `RuntimeMemoryAuditTest` stay consistent. The new heap object is traced by the collector: it is a `SCAN` block, and its interior pointers must be covered.

## Review Focus

- **Exactly-one-arm evaluation:** arm order, a later arm never run, and no double evaluation of the target. Test `match_order` (Task 2).
- **Payload lifetimes under the collector:** a payload held only through a sum value in a map or array, or returned across modules, under `SIYO_GC_STRESS=1`. Test via `GcStressNativeTest` over the new cases (Task 2).
- **Type identity:** two types or modules declaring the same variant name, and qualified versus bare construction. Test `modules_sum` (Task 3).
- **Erased sum values:** a sum value passed through `any`, then matched or cast back, including the wrong-type CCE text. Test `sum_any` (Task 3).
- **Optimisation independence:** extend `FloatOptLevelsNativeTest`, or add `SumOptLevelsNativeTest`, so every new case runs at `-O0`, `-O1` and `-O2` (Task 3).

---

### Task 1: Probe matrix and RED cases

- [ ] **Step 1:** Probe the reference on every construct listed in the goal. Record the results in `docs/evidence/f7-sum/probe-matrix.md`, with probe sources and raw outputs under `docs/evidence/f7-sum/probes/`. For each construct, record whether the reference runs it, gives a bind error, fails with a VerifyError or raises a run-time exception, with the exact text.
- [ ] **Step 2:** Write oracle-generated corpus and module cases for each accepted construct, grouped as `sum_core_*`, `match_*`, `sum_any_*` and `modules_sum*`. They fail today: save the RED log under `docs/evidence/f7-sum/red/`.
- [ ] **Step 3:** Commit, without pushing.

### Task 2: Core sum values and match

- [ ] **Step 1:** Implement the runtime object, the constructors, printing, equality and hashing.
- [ ] **Step 2:** Implement `match` and if-expression lowering: variant, value and default arms, bindings, result slots, and arms that throw or return.
- [ ] **Step 3:** Accept these in the validator. Constructs the reference cannot run stay rejected, with pinned diagnostics.
- [ ] **Step 4:** Make the `sum_core_*` and `match_*` cases pass, including under GC stress.

### Task 3: `any`, containers, modules, exceptions, optimisation levels, docs

- [ ] **Step 1:** Make the `sum_any_*` and `modules_sum*` cases pass. Add the `-O0`/`-O2` test.
- [ ] **Step 2:** Update `docs/SUBSET.md` and the ROADMAP.

### Final: whole-feature review, one fix wave, final gates, fresh clone, push, CI
