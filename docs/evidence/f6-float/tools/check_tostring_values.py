#!/usr/bin/env python3
"""Checks that every line of the reference output parses back to the intended
double (so the Siyo construction m * 2^e was exact).
    python3 check_tostring_values.py OUT.values float_tostring_values.expected"""
import math, struct, sys
want = [int(l, 16) for l in open(sys.argv[1])]
got = open(sys.argv[2]).read().splitlines()
assert len(want) == len(got), (len(want), len(got))
bad = 0
for w, g in zip(want, got):
    d = float(g)
    b = struct.unpack('<Q', struct.pack('<d', d))[0]
    if not (b == w or (math.isnan(d) and (w >> 52) & 0x7FF == 0x7FF and w & ((1 << 52) - 1))):
        bad += 1; print('MISMATCH', hex(w), g)
print(len(got), 'lines,', bad, 'mismatches')
sys.exit(1 if bad else 0)
