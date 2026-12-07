#!/bin/bash
# measure.sh: every workload at N = 5000 20000 80000 320000 with the new runtime; with the old one
# while the run's projected wall time (quadratic from the previous N) stays <= 60 s.
S=$(dirname "$0")
B=/home/urunsiyabend/.hermes/automation/siyollvm/bounded.py
for w in char_loop for_in_string mixed substring_loop; do
  for r in old new; do
    prev_n=0; prev_wall=0
    for n in 5000 20000 80000 320000; do
      if [ "$r" = old ] && [ "$prev_n" != 0 ]; then
        proj=$(python3 -c "print(int($prev_wall * ($n / $prev_n) ** 2 > 60))")
        if [ "$proj" = 1 ]; then echo "SKIP r=$r w=$w n=$n projected=$(python3 -c "print(round($prev_wall*($n/$prev_n)**2,1))")s"; continue; fi
      fi
      log=$S/runs/$r-$w-$n.log
      python3 "$B" -- python3 "$S/timed.py" "$S/$r/$w" "$n" "$S/runs/$r-$w-$n.stdout" > "$log" 2>&1
      echo "launcher_exit=$?" >> "$log"
      line=$(grep '^RESULT' "$log"); echo "$r $w $line $(grep 'BOUNDED accepted' "$log")"
      prev_n=$n; prev_wall=$(echo "$line" | sed -n 's/.*wall=\([0-9.]*\).*/\1/p')
    done
  done
done
