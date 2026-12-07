# R3 Task 1: RED evidence (pre-cache runtime, quadratic offset scans)

- Date: 2026-12-07
- HEAD: `df969e2` (`feat(runtime): index_scan_units work counter in SIYO_RT_STATS`)
  plus the uncommitted Task 1 suite, committed right after as
  `test: non-ASCII indexing scaling workloads (RED: quadratic offset scans)`.
  The runtime is the pre-cache one: `siyo_rt_offset_of` walks from unit 0 on
  every call for a non-ASCII string.
- Command (plain `mvn` is the 768 MiB bounded wrapper):

  ```sh
  mvn -B -Pnative -Dtest=IndexScalingNativeTest -Dsurefire.failIfNoSpecifiedTests=false verify
  ```

- Files: `index-scaling-red.log` (the full Maven log), `bounded-receipt.json`
  (child return code 1, `oom_kill_delta` 0, scope `memory.peak` 348 MiB of 768).

Result: 4 tests, 4 failures, all on the scaling bound
`index_scan_units <= 3 * 64 * operations` at N3 (each failure is reported
twice by the factory). stdout equalled the JVM reference, exit was 0 and
stderr was exactly the stats line at all 12 runs (12 `INDEX` lines, printed
only after those checks). The whole class took 4.4 s.

Units walked per operation grow linearly with N (about `len(s)`: an operation
at index i walks about `2i` units, `i` for `substring`'s begin and `i + 1` for
its end), so the total is quadratic. The bound allows 192 per operation;
at N3 the runtime walks about 20 000, a hundred times over.

| Workload | N | operations | index_scan_units | per operation | bound (3 * 64 * ops) | |
|---|---|---|---|---|---|---|
| char_loop | 5000 | 5000 | 24998000 | 4999.6 | 960000 | over |
| char_loop | 10000 | 10000 | 99996000 | 9999.6 | 1920000 | over |
| char_loop | 20000 | 20000 | 399992000 | 19999.6 | 3840000 | FAIL |
| for_in_string | 5000 | 5004 | 25038348 | 5003.7 | 960768 | over |
| for_in_string | 10000 | 10002 | 100036670 | 10001.7 | 1920384 | over |
| for_in_string | 20000 | 20004 | 400153348 | 20003.7 | 3840768 | FAIL |
| mixed | 5000 | 20045 | 100459812 | 5011.7 | 3848640 | over |
| mixed | 10000 | 40037 | 400758930 | 10009.7 | 7687104 | over |
| mixed | 20000 | 80021 | 1600877262 | 20005.7 | 15364032 | FAIL |
| substring_loop | 5000 | 5004 | 25038348 | 5003.7 | 960768 | over |
| substring_loop | 10000 | 10002 | 100036670 | 10001.7 | 1920384 | over |
| substring_loop | 20000 | 20004 | 400153348 | 20003.7 | 3840768 | FAIL |

The bound is asserted at N3 only; "over" marks N1/N2 rows that would exceed it.
Wall time per native run (bounded helper, before the suite): `char_loop`
0.4 s at N = 20 000 and 1.2 s at 40 000; `mixed` 1.3 s and 4.8 s, consistent
with quadratic growth.
