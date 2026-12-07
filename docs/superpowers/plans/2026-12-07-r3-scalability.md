# R3 — Scalability: linear non-ASCII indexing and distinct-key sorting Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

## Goal and acceptance (owner renewal 2026-12-07; builds on `docs/RUNTIME_READINESS_GOAL.md`)

**Goal:** Remove the quadratic cost of repeated UTF-16 index operations on non-ASCII strings. The affected patterns are a loop over `s[i]` or `substring(s, i, i+1)` and `for c in s`. Reference string semantics must stay byte-for-byte identical, including:
- embedded NUL;
- lone and split surrogates;
- bounds errors and their messages;
- aliases, where a substring shares its parent's bytes;
- collector safety.

As application code, replace the ledger's quadratic insertion sort over distinct keys with a merge sort written in Siyo. This uses only the reference-supported language, with no new builtin.

**Acceptance:**
- **RED first.** A deterministic work counter proves per-operation cost.
- **Correctness.** It is checked against the JVM reference (oracle-generated corpus) and, for the ledger, the independent Python oracle.
- **Scaling.** Measured at increasing non-ASCII sizes, with wall times recorded before and after.
- **Stress.** GC-stress runs of all corpus cases still pass.
- **Gates.** Full final-tree Java/native gates pass, with Surefire/Failsafe XML aggregated by a program.
- **Clean clone and CI.** A fresh remote clone passes, and CI on the exact pushed head is green.
- **Commits.** Pushed without force to `development/native-toolchain`, with author and committer `urunsiyabend@gmail.com`.

**Deferred and documented:** a native `sort` builtin. The reference's `sort(arr, fn)` needs lambdas, which are outside the subset, and inventing a lambda-free builtin would be incompatible with the reference.

**Architecture:** The only per-call O(n) scan in the hot paths is `siyo_rt_offset_of`, which maps a UTF-16 unit to a byte offset; `substring`, `s[i]`/`charAt` and for-in over a string all go through it.

Add a runtime side cache, the **UTF-16 offset index**:
- **Structure.** A direct-mapped table keyed by `SiyoStr*`. Each entry holds checkpoints: byte offsets at every K = 64 UTF-16 units, stored in `malloc`'d memory outside the collected heap.
- **When it applies.** Only to non-ASCII strings with at least 64 units. ASCII strings already use the identity mapping.
- **Incremental growth.** Checkpoints are extended up to the furthest unit queried. A single query therefore costs the same as today, and a full scan costs O(n) in total.
- **Surrogate pairs.** A checkpoint that falls inside a surrogate pair records the pair's start, plus a flag.
- **Collector safety.** The whole table is cleared at every collection, so an address reused after the sweep can never hit a stale entry. Strings are immutable, so no other invalidation is needed.
- **Work counter.** A deterministic counter, `index_scan_units`, counts units walked by `offset_of`. It is added to the `SIYO_RT_STATS` line.

**Tech Stack:** C11 runtime, Java 21/JUnit 5 harness, Siyo (ledger), JVM reference oracle, Python oracle.

## Global Constraints

- Output must stay byte-identical for every existing corpus, module, ledger and memory case, with and without `SIYO_GC_STRESS`.
- Never loosen an existing test.
- Host rules:
  - plain `mvn` is the 768 MiB bounded wrapper;
  - manual runs go through `python3 ~/.hermes/automation/siyollvm/bounded.py --`;
  - scratch files go under `$TMPDIR`;
  - clang is `$SIYOLLVM_CLANG`.
- The runtime stays warning-free and `RuntimeIrTest`/`RuntimeMemoryAuditTest` stay consistent. New `malloc` sites belong in the audit with the reason "holds no heap pointers".

## Review Focus

- **Index edges.** A unit in the middle of a surrogate pair at a checkpoint boundary; a lone high or low surrogate at a boundary; embedded NUL; and `begin == end`, `end == length`, and out-of-range indexes with exact messages. Test `string_index_scaling` corpus plus `RuntimeStringIndexNativeTest` (Task 2).
- **Aliases.** A substring sharing its parent's buffer, then indexed. Two headers over the same bytes. An appended string that extends a buffer while an older header is cached. Test the same suite (Task 2).
- **Collector.** Cached strings that become garbage, a collection, then a new string at a reused address, all under `SIYO_GC_STRESS=1`. Test `RuntimeStringIndexNativeTest` (Task 2).
- **Scaling.** `index_scan_units` per operation stays bounded by about K + 2, independent of N. Test `IndexScalingNativeTest` (Task 1 RED, Task 2 GREEN).

---

### Task 1: Work counter and RED scaling suite

- [ ] **Step 1:** Add `index_scan_units` to the `SIYO_RT_STATS` line. Count the units `siyo_rt_offset_of` walks. Update every test that parses the line so it still accepts it, without loosening any assertion.
- [ ] **Step 2:** Add workloads `src/test/resources/indexing/<name>/main.siyo` that take N as an argument, with expected output per N generated by the JVM reference:
  - `char_loop`: `s[i]` over every index;
  - `substring_loop`: `substring(s, i, i+1)`;
  - `for_in_string`;
  - `mixed`: Latin-1, CJK, emoji pairs, an embedded NUL, and a lone surrogate made with `chr`.
- [ ] **Step 3:** Add `IndexScalingNativeTest`. It checks stdout at every N and asserts `index_scan_units / operations <= 3 * K` at the largest N. Today it is about N/2, so the test FAILS (RED). Save the RED log under `docs/evidence/r3-scalability/red/`.
- [ ] **Step 4:** Commit. Do not push.

### Task 2: UTF-16 offset index

- [ ] **Step 1:** Write the RED tests for `RuntimeStringIndexNativeTest`: C-level and IR-level edge cases, aliases, and GC reuse.
- [ ] **Step 2:** Implement the cache and use it in `siyo_rt_offset_of`. Clear it from the collector.
- [ ] **Step 3:** `IndexScalingNativeTest`, the corpus and GC stress all pass.
- [ ] **Step 4:** Measure wall time at increasing N, before (built from the parent commit's runtime) and after, through the bounded helper. Save the results to `docs/evidence/r3-scalability/scaling/`.
- [ ] **Step 5:** Commit.

### Task 3: Ledger merge sort, docs, review, publish

- [ ] **Step 1:** Replace the ledger's insertion sorts over distinct keys with a merge sort in Siyo.
  - The ordering must be identical to today's: UTF-16 order, and net descending then name for categories.
  - All 27 cases must stay unchanged against both oracles.
  - Add a scaling probe with about 20 000 distinct accounts, with output matching the Python oracle. Record the timing before and after.
- [ ] **Step 2:** Update docs: `docs/SUBSET.md`, the ROADMAP limitations (remove the quadratic note and record what remains), `projects/ledger/README.md`.
- [ ] **Step 3:** Review the whole feature, then make one fix wave.
- [ ] **Step 4:** Run the final gates, then a fresh remote clone, then push, then check CI on the exact head.
