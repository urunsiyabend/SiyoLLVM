#!/bin/sh
set -u
R=/home/urunsiyabend/development/SiyoLLVM-native/docs/evidence/r3-scalability/sorting
X=$TMPDIR/r3t3/ledger-new
for k in 20000 40000 80000; do
  python3 -I $R/gen.py $k in$k.csv
  sha256sum in$k.csv
  for rep in 1 2 3; do
    env LC_ALL=C SIYO_RT_STATS=1 /usr/bin/time -f "k=$k rep=$rep wall=%e user=%U sys=%S rss=%M" $X in$k.csv out$k.txt >/dev/null 2>err; echo "exit=$?"; cat err
  done
done
