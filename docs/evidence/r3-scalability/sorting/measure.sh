#!/bin/sh
# measure.sh REPO SCRATCH OLD_EXE NEW_EXE OUTDIR K...
# For each K: generates input.csv (gen.py, bounded), runs the new native ledger, the Python oracle
# and (unless OLD_SKIP contains " K ") the old native ledger, each in its own directory under
# SCRATCH/kK via run.sh, then compare.py (new vs oracle, old vs oracle). Raw run files are copied to
# OUTDIR/kK/{new,old,oracle}; compare results to OUTDIR/kK/compare-*.json.
set -u
repo=$1; scr=$2; old=$3; new=$4; out=$5; shift 5
here=$(cd "$(dirname "$0")" && pwd)
B=/home/urunsiyabend/.hermes/automation/siyollvm/bounded.py
for k in "$@"; do
  d=$scr/k$k; rm -rf "$d"; mkdir -p "$d/new" "$d/old" "$d/oracle" "$out/k$k"
  python3 "$B" -- python3 -I "$here/gen.py" "$k" "$d/input.csv" > "$out/k$k/gen.bounded.txt" 2>&1
  sha256sum "$d/input.csv" | sed "s#$d/##" > "$out/k$k/input.sha256"
  for w in new old oracle; do cp "$d/input.csv" "$d/$w/"; done
  sh "$here/run.sh" "$d/new" new "$new" input.csv out.txt
  sh "$here/run.sh" "$d/oracle" oracle python3 -I "$repo/projects/ledger/oracle/ledger.py" input.csv out.txt
  python3 -I "$here/compare.py" "$d/new" "$d/oracle" > "$out/k$k/compare-new-oracle.json"
  case " ${OLD_SKIP:-} " in
    *" $k "*) echo "old skipped" > "$out/k$k/old-skipped.txt" ;;
    *) sh "$here/run.sh" "$d/old" old "$old" input.csv out.txt
       python3 -I "$here/compare.py" "$d/old" "$d/oracle" > "$out/k$k/compare-old-oracle.json" ;;
  esac
  for w in new old oracle; do
    [ -f "$d/$w/exit" ] || continue
    mkdir -p "$out/k$k/$w"
    cp "$d/$w/stdout" "$d/$w/stderr" "$d/$w/exit" "$d/$w/time.txt" "$d/$w/receipt.json" "$d/$w/bounded.txt" "$out/k$k/$w/"
    wall=$(sed -n 's/.*Elapsed (wall clock) time (h:mm:ss or m:ss): //p' "$d/$w/time.txt")
    rss=$(sed -n 's/.*Maximum resident set size (kbytes): //p' "$d/$w/time.txt")
    echo "k=$k $w exit=$(cat "$d/$w/exit") wall=$wall rss_kb=$rss $(grep '^siyo-rt:' "$d/$w/stderr")"
  done
  echo "k=$k new-vs-oracle $(cat "$out/k$k/compare-new-oracle.json")"
  [ -f "$out/k$k/compare-old-oracle.json" ] && echo "k=$k old-vs-oracle $(cat "$out/k$k/compare-old-oracle.json")"
done
