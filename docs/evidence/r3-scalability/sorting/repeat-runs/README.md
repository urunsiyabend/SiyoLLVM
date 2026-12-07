# Repeated runs of the new ledger at 20 000, 40 000 and 80 000 keys

Added after the final review, because the single runs in `../README.md` are noisy at this resolution.
Three runs each, with the committed generator (`../gen.py K`) and the committed `ledger-new`
executable (sha256 `c5a292bd...2828`, matches `../executables.sha256`), under `bounded.py`
(`receipt-rerun.json`: return code 0, oom_kill_delta 0). Wall time is `/usr/bin/time` elapsed (10 ms).
Inputs are not committed; their hashes are in `probe-stdout.txt` (20 000: `bfa63b73...`, 40 000:
`3c4697a8...`, 80 000: `bcabac19...`; the 20 000 and 40 000 sizes match the single-run table).
Every run exits 3 (the generator's invalid rows), as in the single runs.

`probe.sh OUTDIR` is the script that produced `probe-stdout.txt` (all stats lines and times).
`probe-reviewer-original.sh` and `receipt-reviewer-run.json` are the reviewer's first run of the same
probe, whose per-run output was overwritten; the figures below are from the re-run and agree with the
reviewer's to within 0.02 s.

| K | wall, 3 runs (s) | collections | heap_peak_kb | index_scan_units |
|---|---|---|---|---|
| 20 000 | 0.38 / 0.37 / 0.36 | 31 | 25 051 / 25 050 / 25 050 | 77 090 209 |
| 40 000 | 0.84 / 0.86 / 0.85 | 32 | 49 991 | 154 779 709 |
| 80 000 | 1.91 / 1.92 / 1.92 | 33 | 100 288 | 310 719 814 |

- Wall time: x2.3 from 20 000 to 40 000 (0.37 to 0.85 s medians), x2.26 from 40 000 to 80 000
  (0.85 to 1.92 s). Close to linear with a small log factor, not the x3.2 / x1.7 of the single runs.
- `index_scan_units` is identical across runs and doubles (x2.008 and x2.007) per doubling;
  `collections` is nearly flat (31, 32, 33); `heap_peak_kb` roughly doubles with the input.
