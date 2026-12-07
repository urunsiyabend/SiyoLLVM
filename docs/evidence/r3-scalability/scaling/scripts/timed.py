"""timed.py EXE N OUT: runs EXE N (LC_ALL=C, SIYO_RT_STATS=1), stdout to OUT; prints wall seconds,
exit code, operations= and index_scan_units= on one line."""
import os, re, subprocess, sys, time
exe, n, out = sys.argv[1], sys.argv[2], sys.argv[3]
env = dict(os.environ, LC_ALL="C", SIYO_RT_STATS="1")
t0 = time.monotonic()
p = subprocess.run([exe, n], env=env, capture_output=True)
wall = time.monotonic() - t0
open(out, "wb").write(p.stdout)
ops = re.search(rb"^operations=(\d+)", p.stdout, re.M)
units = re.search(rb"index_scan_units=(\d+)", p.stderr)
print(f"RESULT exe={exe} n={n} exit={p.returncode} wall={wall:.3f} operations={ops.group(1).decode() if ops else '?'} "
      f"index_scan_units={units.group(1).decode() if units else '?'}")
sys.exit(p.returncode)
