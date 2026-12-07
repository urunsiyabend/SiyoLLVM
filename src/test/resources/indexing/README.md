# Indexing scaling workloads (R3)

Each directory is one workload for `IndexScalingNativeTest`
(`src/test/java/siyollvm/nativegate/`). Its `main.siyo` takes N as its first
argument, builds a non-ASCII string of at least N UTF-16 units by repeating a
short piece, indexes it at every position, and prints its length, an
`operations=<ops>` line (the index operations performed) and checksums of
what it read.

| Workload | Piece | Index operations |
|---|---|---|
| `char_loop` | `aé語😀` | `s[i]` at every index |
| `substring_loop` | `ü€ñ𝄞x` | `substring(s, i, i + 1)` at every index |
| `for_in_string` | `жλ字🎉q` | `for c in s` |
| `mixed` | `ñ語😀`, NUL, `x`, `chr(55296)`, `yÅ🎉中`, `chr(56320)`, `z` | `s[i]`, `substring(s, i, i + 2)`, `substring(s, i, i + 3)` at every index (many begin or end inside a surrogate pair), then `for c in s`, counting NULs and lone surrogates |

`sizes` lists N1 N2 N3. `expected-<N>.stdout` is the stdout of the JVM
reference (siyoc 0.9.0 at SiyoCompiler 02c2262, see
`scripts/reference-oracle.sh`) for that N, generated with

```sh
python3 ~/.hermes/automation/siyollvm/bounded.py -- sh scripts/memory-oracle.sh src/test/resources/indexing/<name>
```

(the memory workloads' script: it runs the reference at each N in `sizes`,
requires exit 0 and empty stderr, and writes `expected-<N>.stdout`). After
changing a workload or its sizes, regenerate and review its expectations.
