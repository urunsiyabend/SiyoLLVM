#!/bin/sh
# build.sh <old|new>: links each workload's IR with that runtime, as Clang.compile does.
set -eu
S=$(dirname "$0")
for w in char_loop for_in_string mixed substring_loop; do
  "$SIYOLLVM_CLANG" -O1 -fverify-intermediate-code -w -x ir "$S/ir/$w.ll" -x c -std=c11 "$S/$1/siyo_rt.c" -pthread -o "$S/$1/$w"
done
