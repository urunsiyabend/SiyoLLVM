# SDD ledger — plan: docs/superpowers/plans/2026-12-07-r3-scalability.md
Goal/acceptance: in the plan's first section; docs/RUNTIME_READINESS_GOAL.md

## Preflight scan
| Pair / task | Produces vs consumes | Finding |
|---|---|---|
| T1→T2 | index_scan_units counter + IndexScalingNativeTest bound consumed unchanged by T2 | consistent |
| T1 self | stats line gains a field; existing parsers must keep working without loosening | noted |
| T2 self | cache cleared at every collection (address reuse) | consistent |
| T3 self | merge sort must reproduce exact existing order; oracles unchanged | consistent |
Ruling: offset index as a GC-cleared side cache keyed by header pointer (literal headers are read-only constants, so no header field) — cost if wrong: extra malloc'd memory bounded by table size
Ruling: no native sort builtin (reference sort needs lambdas); ledger merge sort in Siyo instead — cost if wrong: none (application code)
Task 1: implementer DONE df969e2 (counter) + 53a0d4d (RED suite): 4/4 fail on bound only, stdout = JVM at 12 runs; units/op ≈ len(s) (5k/10k/20k)
Task 1: note: one trivial `bin/siyollvm --help` ran outside bounded.py (no side effects) — process slip, reminded in later dispatches
Task 1: review approved (oracle re-run byte-identical; parsers stricter; no failure-ignore committed)
Task 1: minor (→Task 2 requirement): checkpoint build/extend walks MUST be counted in index_scan_units, with an exact-count unit test; also assert per-op units N-independent (N1 vs N3)
Task 1: complete (commits 89cb29b..53a0d4d) — not pushed (RED)
Task 2: implementer DONE d7ac535 (index) + b858d39 (scaling evidence): IndexScaling GREEN units/op 63–66 flat; 80k char_loop 4.54 s → 0.010 s; gates java 393, native 790; concern: GC clear causes rebuild (stress mode quadratic again), 64-slot eviction
Task 2: review approved (line-by-line; randomized differential vs pre-cache runtime 6 seeds + 2 GC-stress runs: 0 failures, identical hashes)
Task 2: minor (→Task 3 docs): document stress-mode quadratic rebuild and 64-slot direct-mapped collision cliff (zip-style loops over two colliding large strings); optional: keep table on clear
Task 2: complete (commits 8083316..b858d39, review clean)
Task 2: controller verified string_index_scaling.expected via oracle: byte-identical
Task 3: 3224e6b (merge sort), 02c3748 (sorting evidence: 40k keys old 17.66 s → new 1.17 s; oracle match), 58d9556 (docs); oracle-jvm diff -r clean; gates java 393, native 790
Final review: no Critical; Important doc placeholders + Minor evidence wording; ONE fix wave cd57eb2 (repeat-run artefacts committed; controller verified input hashes match); scoped re-review: all addressed; two minor wording precisions applied by controller (docs only)
Final gates at 39028c160167ae904a92813bc7370fddfbe01118: java 393+2, native 790+2 (IndexScaling 4, RuntimeStringIndex 2, GcStress 146, corpus 102, modules 17, ledger 27+27, MemoryBounds 8; 0 skipped), requires-clang OK, receipts rc 0 / oom 0
Published: 4f1c358 (remote verified), CI run 47781244112 success (Java + Native; R3 suites ran, 0 skipped); fresh remote clone gates green (393+2 / 790+2)
