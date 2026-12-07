#!/bin/sh
# usage: probe.sh OUTDIR   (needs $TMPDIR/r3t3/ledger-new, the committed ledger-new executable)
set -u
R=/home/urunsiyabend/development/SiyoLLVM-native/docs/evidence/r3-scalability/sorting
X=$TMPDIR/r3t3/ledger-new
O=$1
cd "$O"
sha256sum $X
for k in 20000 40000 80000; do
  python3 -I $R/gen.py $k in$k.csv
  sha256sum in$k.csv
  for rep in 1 2 3; do
    env LC_ALL=C SIYO_RT_STATS=1 /usr/bin/time -f "k=$k rep=$rep wall=%e user=%U sys=%S rss=%M" $X in$k.csv out$k.txt >/dev/null 2>err$k.$rep; echo "exit=$?"; cat err$k.$rep
  done
done
