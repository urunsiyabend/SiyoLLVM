# F6 probe matrix: `float` (Java `double`)

Date 2026-12-07, HEAD e775cee, reference `siyoc` 0.9.0 at SiyoCompiler 02c2262
(OpenJDK 21.0.12.1), SiyoLLVM `target/siyollvm-0.1.0-SNAPSHOT.jar` (built
2026-12-07 11:31; no compiler source change since 58d9556).

## How the probes were run

- `probes/{lit,core,any,conv,math,mod}/*.siyo`: one small program per
  construct where the reference may reject it (bind/parse error, VerifyError),
  and one batched program per area where it runs (`arith`, `compare`,
  `printing`, `funcs`, `any_values`, `maps`, `exceptions`, `nulls`, `toint`,
  `parsefloat`, `math`, `mod/modules_float`).
- `probes/tools/run.py OUT.json PROBES...` copies each program to `$TMPDIR`
  and runs, each through `python3 ~/.hermes/automation/siyollvm/bounded.py --`
  under `LC_ALL=C` from the copy: `java -jar
  ~/.cache/siyollvm-oracle/siyoc-02c2262/target/siyo-compiler-0.9.0.jar run
  <file>`, then `bin/siyollvm build <file> -o prog` and, if accepted,
  `./prog`. Exit codes come from each bounded `receipt.json`. Raw stdout,
  first stderr line and exit code of all three are in `probes/results.json`
  (the last run of each probe); `python3 probes/tools/table.py
  probes/results.json` prints `probes/table.md`, the per-probe table.
- SiyoLLVM today: 79 of the 80 probes are rejected at compile time
  (`[llvm] float values are not supported by SiyoLLVM`, `conversions from
  int/long to float are not supported`, `parameters of type float …`, `the
  builtin parseFloat()/toInt() is not supported`, `Module 'std/math' not
  found`) or with the same bind/parse error as the reference; the one accepted
  probe (`toint_long_big`, `toInt(long)`) involves no float.
- Final-review fix (2026-12-07, on top of e11784d): rows 49–56 come from
  `probes/trymix/*.siyo` (try expressions mixing float with int/long/any) and
  `probes/push/*.siyo` (push of a float through declared element types), run
  with the same `probes/tools/run.py` against the SiyoLLVM build of the fix;
  results in `probes/results-final-fix.json` (the try-mix probes ran on
  e11784d, the push probes on the fix's build). For every probe the reference
  runs and SiyoLLVM accepts, the native stdout, first stderr line and exit
  code equal the reference's; the reference-running probes SiyoLLVM rejects
  are `push_mut_struct`, `push_arr_of_struct` and `push_field_int` (row 56).
  "SiyoLLVM today" in those rows describes the fix's build.

## Summary by construct

"bind error" is the binder's diagnostic (exit 1, nothing runs; SiyoLLVM
reports the same diagnostic today, since it runs the same binder).
"SiyoLLVM today" is `rejects` when it reports an `[llvm] … not supported`
diagnostic or `Module 'std/math' not found`.

| # | construct | reference | SiyoLLVM today | RED case |
|---|---|---|---|---|
| 1 | literal `1.5`, `0.1`, `-0.0` (unary minus on `0.0`), `00012.50`, long digit strings | `digits.digits` only; value = `Double.parseDouble(text)`: `123456789.123456789` → `1.2345678912345679E8`, 400-digit integer part → `Infinity`, 400 leading zeros → `0.0`, `0.000…049` → `4.9E-324` | rejects | `float_core_literals` |
| 2 | `1e3`, `1.5e3`, `.5`, `1.`, `1.0f`, `1.0d`, `0x1p3`, `1_000.5` | parse error (`Unexpected token: <IdentifierToken>, expected <CommaToken>` / `<DotToken>` / `<CloseParenthesisToken>`) | same parse error | none (stay errors) |
| 3 | `1.5L` | bind error `The number 1.5L is not a valid long` | same | none |
| 4 | `typeName(1.5)` (also of an `any` holding a Double, of `parseFloat(…)`, of `math.floor(…)`) | `""` (empty), not `"float"` | rejects | `float_core_literals`, `float_any_values`, `float_math_std` |
| 5 | `+ - * / %` on floats | DADD/DSUB/DMUL/DDIV/DREM: `-7.5 % 2.0` = `-1.5`, `7.5 % -2.0` = `1.5` (C `fmod` semantics) | rejects | `float_core_arith` |
| 6 | mixed int/long/float (`1 + 2.5`, `7L / 2.0`, `10 % 3.5`, `1 + 2L + 0.5`) | the narrower operand widens (I2D/L2D) to the wider type: int < long < float | rejects (`conversions from int to float`) | `float_core_arith` |
| 7 | large longs widened | `9007199254740993L + 0.0` = `9.007199254740992E15`; `Long.MAX + 0.0` = `9.223372036854776E18` | rejects | `float_core_arith`, `float_core_compare` |
| 8 | `/ 0.0`, `% 0.0`, `/ 0`, `% 0` with a float operand | no exception: `Infinity`, `-Infinity` (`1.0 / -0.0`), `NaN` (`0.0/0.0`, `1.0 % 0.0`, `1.0 % 0`, `inf % 2.0`); `2.0 % inf` = `2.0` | rejects | `float_core_arith` |
| 9 | unary minus, unary plus | DNEG: `-(0.0)` = `-0.0`, `-nan` = `NaN`; `0 * -1.0` = `-0.0` | rejects | `float_core_arith` |
| 10 | unary minus on a **long** (`-9223372036854775807L`, `-3L`, `-2147483648`) | bind error `Unary operator '-' is not defined for type <class java.lang.Long>` (not float-specific; probes use `0L - …`) | same | none |
| 11 | `f += 1`, `-= 0.25`, `*= 2L`, `/= 4`, `s += 1.5` (string) | runs, the int/long right side widens | rejects | `float_core_arith` |
| 12 | `f %= 2.0` | parse error (`%=` does not exist) | same | none |
| 13 | `i += 1.5`, `i = 1.5` (int), `l += 1.5` (long), `mut x: int = 1.5`, `fn f() -> int { return 1.5 }`, `f(1.5)` for an `int` parameter, `xs[1.0]` | bind errors (`Cannot convert type Double to Integer/Long`, `Cannot return type …`, `Parameter 'n' expects type …`) | same | none |
| 14 | `f = 7` / `g = 7` (assigning an **int to a float variable or global after its declaration**) | **bind error** `Cannot convert type <class java.lang.Integer> to <class java.lang.Double>`; but declaration (`mut f: float = 3`, `= 3L`), parameter, return, struct-field write (`p.x = 4`), element write (`xs[0] = 4`), `push(fs, 1)` and compound assignment all widen | same (bind error) | widening sites in `float_core_functions` |
| 15 | `==`, `!=`, `<`, `<=`, `>`, `>=` on floats | DCMPG then IF<cond>: `0.0 == -0.0` true; **with NaN on either side: `==`, `<`, `<=` false, `!=`, `>`, `>=` TRUE** (`nan > 1.0`, `1.0 > nan`, `nan >= nan`, `1L >= nan` all true); same in `if`/`while` conditions and `&&`/`||` | rejects | `float_core_compare` |
| 16 | int/long vs float comparisons | widen first: `1 == 1.0`, `9007199254740993L == 9007199254740992.0` true, `Long.MAX == 9223372036854775808.0` true | rejects | `float_core_compare` |
| 17 | float with `&`, as a condition, `"a" < 1.5` | bind errors | same | none |
| 18 | `println`/`print`/`toString`/`"x" + f`/`f + "x"`/`"$f"`/`"${e}"` | `Double.toString` (JDK 21, shortest repr): `1.0E7`, `9999999.999999998`, `0.001`, `9.99E-4`, `1.0E23`, `2.0E22`, `1.0E-5`, `4.294967296E9`, `NaN`, `Infinity`, `-0.0`; `1 + 2.5 + "s"` = `3.5s`, `"s" + 1 + 2.5` = `s12.5` | rejects | `float_core_print`, `float_tostring_values` (6321 values) |
| 19 | float globals (`mut g: float = 1`, `imut k: float = 3L`), parameters, returns, recursion | runs; int/long arguments and returned values widen for **local** functions (`half(5)`, `return 3`) | rejects | `float_core_functions` |
| 20 | struct fields `struct P { x: float }` | runs; an int in a literal or write widens (`P { x: 1 }` prints `x: 1.0`); unset field read → NPE `Cannot invoke "java.lang.Number.doubleValue()" because the return value of "java.util.Map.get(Object)" is null` (also for `println(p.x)`) | rejects | `float_core_functions`, `float_any_nulls`, `float_any_uncaught_field` |
| 21 | arrays `float[]`, `[1.0, 2.5]`, `float[] = [1, 2, 3]`, `= [1L, 2L]`, `push`, `pop`, `xs[i] += …`, `for x in`, nested, printing | runs, prints `[1.0, 2.5]`, `[NaN, -0.0, Infinity]` | rejects | `float_core_functions` |
| 22 | mixed literal `[1, 2.5]` (also declared `float[]` or `any[]`) | bind error (elements must have the first element's type) | same | none |
| 23 | `push(xs, 1.5)` on an **`int[]`** | **runs**, prints `[1, 2, 1.5]` (no check) | rejects | none: stays rejected (would put a Double in an int array) |
| 24 | float in `any` (declaration, parameter, `any[]` via `push`) | boxed `Double`; prints as `Double.toString` | rejects | `float_any_values` |
| 25 | `==` with an `any` (Objects.equals) | `Double.equals`: NaN == NaN **true**, `0.0 == -0.0` **false**, Double vs Integer/Long (`1.0` vs `1`, `1L`) **false**, `any(4) == 4.0` false | rejects | `float_any_values` |
| 26 | `any` → float (`imut f: float = a`, catch `e: float`, `math.sqrt(a)`) | `Number.doubleValue()`: an Integer or Long converts (`4` → `4.0`); String → CCE `class java.lang.String cannot be cast to class java.lang.Number (…)`; null → helpful NPE naming `<local0>` (deviation, not a corpus case) | rejects | `float_any_values`, `float_any_nulls`, `float_any_uncaught_unbox` |
| 27 | `a + 1.5` (`a` any) | unbox via Number (`any(4) + 1.5` = `5.5`, `any(2L) + 1.5` = `3.5`); `any(1.5) + 1` → CCE `Double → Integer`; `+ 1L` → CCE `Double → Long` | rejects | `float_any_values`, `float_any_nulls`, `float_any_uncaught_cast` |
| 28 | `a = 1.5` after declaration, `return 1.5` from `-> any` | **VerifyError** `Bad type on operand stack` | rejects | none: stays rejected |
| 29 | map keys `Map<any, string>` with `1`, `1L`, `1.0`, `0.0`, `-0.0`, NaN ×3 | 6 distinct keys: `{1: int, 1: long, 1.0: float, 0.0: zero, -0.0: negzero, NaN: nan3}` (every NaN is one key) | rejects | `float_any_maps` |
| 30 | `Map<string, float>` values (literal widening `{"b": 2}`, `v["c"] = 3`, `v["a"] += 1`), `Map<float, int>`, `{1.5: "x", 2: "y"}`, `keys()`, `for k in` | runs | rejects | `float_any_maps` |
| 31 | missing key read as float (`v["zz"]`, even in `println`) | NPE `Cannot invoke "java.lang.Number.doubleValue()" because the return value of "codeanalysis.SiyoMap.get(Object)" is null` | rejects | `float_any_nulls`, `float_any_uncaught_map` |
| 32 | `throw 1.5`, `throw nan`, `catch e`, `catch e: float`, `catch e: any`, `try` expression of float | runs; `catch e: int` on 1.5 → CCE `Double → Integer`; `catch e: float` on `1` → `1.0`, on `7L` → `7.0`, on `"s"` → CCE `String → Number` | rejects | `float_any_exceptions` |
| 33 | uncaught `throw 2.5` / `throw 0.0/0.0` | stderr `codeanalysis.SiyoThrow: 2.5` / `NaN`, exit 1 | rejects | `float_any_uncaught_throw`, `float_any_uncaught_nan` |
| 34 | `error(1.5)` | bind error `Parameter 'message' expects type String` | same | none |
| 35 | `toInt(float)` | D2I: truncation toward zero; NaN → 0; ±Infinity and out of range saturate to `2147483647`/`-2147483648`; `-0.0` → 0 | rejects | `float_conv_toint` |
| 36 | `toInt(5)`, `toInt(5L)`, `toInt("42")` | 5, 5, 42 | rejects (the case also uses floats) | `float_conv_toint` |
| 37 | `toInt(a)` with `a: any` (holding 1.5 or 7) | **VerifyError** | rejects | none: stays rejected |
| 38 | `toFloat(int)`, `toDouble(int)` | I2D (`toFloat(-2147483648)` = `-2.147483648E9`) | rejects | `float_conv_toint` |
| 39 | `toFloat(5L)`, `toDouble(5L)`, `toFloat(1.5)`, `toFloat("1.5")`, `toLong(1.5)`, `parseInt(1.5)` | bind errors (`Parameter 'value' expects type <class java.lang.Integer>` …) — **there is no long→float or float→long conversion builtin**; widening by declaration (`imut d: float = m`) is the only long → float route | same | none |
| 40 | `parseFloat(s)` | `SiyoRuntime.safeParseDouble`: `Double.parseDouble`, NumberFormatException → `0.0`. Accepts: surrounding chars ≤ U+0020 (Java `trim`: `"\t3.5\n"`, `"\r1.5"`), sign `+`/`-`, `1e3`, `1E3`, `1e+3`, `.5`, `5.`, suffixes `f F d D` (`"1d"` → 1.0), hex with a `p` exponent (`0x1p3` → 8.0, `0X1.8P1`, `0x1.p0`, `0x.8p1`), `Infinity`, `+Infinity`, `-Infinity`, `NaN`, `-NaN`, `-0` → `-0.0`, correctly rounded (`2.5E-324` → `4.9E-324`, `2.4E-324` → 0.0, `1.7976931348623159E308` → Infinity, `1e400` → Infinity, 30-digit integers). Gives `0.0`: `""`, `" "`, `inf`, `infinity`, `nan`, `Infinityx`, `NaNx`, `1.5L`, `0x10`, `0x1` (no `p`), `0x`, `1_000`, `1,5`, `12abc`, `1e`, `e3`, `--1`, `1.2.3`, `1 2`, `abc` | rejects (`the builtin parseFloat() is not supported`) | `float_conv_parsefloat` |
| 41 | `parseFloat(a)` with `a: any` | string: parsed; null → NPE `Cannot invoke "String.trim()" because "in" is null` (JDK-internal names; **unlike `parseInt(null)`, which is 0**) | rejects | `float_conv_parsefloat`, `float_any_nulls` |
| 42 | `std/math` `sqrt` | `StrictMath.sqrt` (correctly rounded): `sqrt(-1.0)` NaN, `sqrt(-0.0)` `-0.0` | rejects (`Module 'std/math' not found`) | `float_math_std` |
| 43 | `math.floor`, `math.ceil` | return **int**: `toInt(StrictMath.floor(n))`: `floor(-2.5)` = -3, `ceil(-0.5)` = 0, NaN → 0, ±Infinity and `±3000000000.5` saturate | rejects | `float_math_std` |
| 44 | `math.abs`, `min`, `max` | int only (`abs(MIN_VALUE)` = MIN_VALUE); `abs(-2.5)`, `min(1.5, 2.5)` bind errors; `abs(-3L)` bind error | rejects | `float_math_std` (int forms) |
| 45 | `math.pow` | `StrictMath.pow` (fdlibm): `pow(2.0, 10.0)` 1024.0, `pow(10.0, -2.0)` 0.01, `pow(nan, 0.0)` 1.0, `pow(0.0, -1.0)` Infinity | rejects | none: out of scope (plan) |
| 46 | `math.sqrt(2)` (int argument to a **module** function), `lib.half(3)` cross-module | **bind error** `Parameter 'n' expects type Double but was given Integer` — module functions do not widen arguments, local ones do | same | none |
| 47 | `math.PI` | bind error `Name 'math' does not exist` (no such member) | `Module 'std/math' not found` | none |
| 48 | module float globals, functions, struct with float fields, NaN through a module call | runs | rejects | `modules/modules_float` |
| 49 | try expression mixing float and int/long, value from the body: `imut v = try { 1.5 } catch e { 0 }`, `try { 1.5 } catch e { 4L }`, `try { it(false) } catch e { 2.5 }`, `try { lt(false) } catch e { 2.5 }`, typed `imut t: float = …`, `imut t: int = try { 1 } catch e { 2.5 }`, `mut` locals, conditions | runs; the local takes the **body's** static type: `try { 1 } catch e { 2.5 }` is an int (`1`, `w / 2` = `0`), `try { 1.5 } catch e { 0 }` a float; a typed float local from an int/long body converts (`3.0`) | same output (final-fix probes `probes/trymix/`) | `float_any_try_mix` |
| 50 | the same with the catch value used: `try { ft(true) } catch e { 0 }` / `{ 4L }` (int/long into a float try) | runs: the catch value is boxed and read back through `Number.doubleValue()`: `0.0`, `4.0` | same output | `float_any_try_mix` |
| 51 | float catch value into an int/long try: `imut w = try { it(true) } catch e { 2.5 }` (also `mut`, typed `float` local from an int body, `return try … ` from a float function, `any` target) | runs, then **ClassCastException** `class java.lang.Double cannot be cast to class java.lang.Integer` (`…Long` for a long body); catchable | same output and exit (uncaught: exit 1, same stderr line) | `float_any_try_mix` (caught) |
| 52 | try mixing through `any`: `try { a } catch e { 2.5 }` with `a: any = 1` / `5L`, typed float local; `imut c: any = try { 1 } catch e { 2.5 }`; passing such a local to an `any` parameter | runs: inferred local is an `any` (`1`); a typed float local unboxes via `Number.doubleValue()` (`2.0`, `6.0`) | same output | `float_any_try_mix` |
| 53 | try mix as an operand or literal element: `(try { 1 } catch e { 2.5 }) + 1`, `{"k": try …}`, `S { x: try … }` | **VerifyError** `Instruction type does not match stack map` | rejected: `try expressions here (…) are` (the existing try-position rule) | none |
| 54 | `imut t: long = try { 1.5 } catch e { 4L }`, `imut xs: float[] = [1.5, try { it(false) } catch e { 2.5 }]` | bind errors (`Cannot convert type <class java.lang.Double> to <class java.lang.Long>` / `Integer> to <class java.lang.Double>`) | same | none |
| 55 | `push(s.xs, 2.5)` with a struct field declared `float[]`/`any[]` (struct-literal `imut` local, typed local or parameter, nested struct `o.i.xs`, declared `S[]` element), `push(f(), 2.5)` with `f` declared `-> float[]`, `push(xs[0], 3.5)` with `xs: Array<float[]>`, `push(m["k"], 3.5)` with `m: Map<string, float[]>`, `push(pop(xs), …)` | runs, pushes onto the held array | was rejected; now accepted (declared element type followed as `TypeResolver.declaredTypeNameOf` does), same output (`probes/push/`) | `float_core_push_declared` |
| 56 | `push(s.xs, 2.5)` where `s` is an inferred `mut` struct local, or `rs[0].xs` for an inferred array of structs `imut rs = [S {…}]`; `push(s.xs, 2.5)` with `xs: int[]` | runs (`[1, 2.5]` for the int field: a Double in an int array) | still rejected (`push() of a float onto an array not known to hold floats or any values is`); workaround `imut xs: float[] = s.xs; push(xs, 2.5)` (same array: `s.xs` shows the push on both) or declare the type (`mut s: S`, `imut rs: S[]`) | `float_core_push_declared` (workarounds) |

Constructs the reference runs that SiyoLLVM rejects today: rows 1, 4–9, 11,
14 (widening sites), 15, 16, 18–21, 24–27, 29–33, 35, 36, 38, 40–44, 48. All
have RED cases (19 corpus cases, 1 module case; `red/README.md`). Rows 23,
28 and 37 run or fail oddly on the reference and stay rejected; row 45
(`pow`) is out of scope by the plan. The rest are parse/bind errors that
SiyoLLVM reproduces already.

## `float_tostring_values`

Generated by `tools/gen_tostring_values.py` (seeded, deterministic):

    python3 ~/.hermes/automation/siyollvm/bounded.py -- python3 docs/evidence/f6-float/tools/gen_tostring_values.py \
        src/test/resources/native/float_tostring_values.siyo $TMPDIR/f6values.txt

6317 finite non-zero doubles, each built exactly in Siyo as `m * 2^e` with a
long `|m| < 2^53` (widened by declaration, exact) and `2^e` from a table built
by halving 1.0 1074 times and doubling (exact); negatives by negating the
product. They cover MIN_VALUE, MAX_VALUE, MIN_NORMAL and neighbours, the
largest subnormals, `1e-3` and `1e7` ± 8 ulps, every power of ten
`1e-323…1e308` with both neighbours and `2e`/`5e` forms, powers of two (every
third, all near both ends), `2^53 - k`, `1e17 + 8k`, 1400 random bit patterns,
300 random subnormals, 300 short-mantissa values and 300 full-mantissa values
in the plain range. Then `-0.0`, `NaN`, `Infinity`, `-Infinity`. Expectation
by the oracle; `tools/check_tostring_values.py $TMPDIR/f6values.txt
src/test/resources/native/float_tostring_values.expected` checked that every
one of the 6321 printed lines parses back (Python `float`) to exactly the
intended bits: `6321 lines, 0 mismatches`. So the construction is exact and
the case tests `Double.toString` only (plus long → float widening, float `*`,
unary minus and a `float[]` global).

## Behaviours a C implementation will get wrong by default

1. **NaN ordering**: the reference's DCMPG makes `>`/`>=` TRUE whenever
   either operand is NaN (`<`/`<=`/`==` false, `!=` true). The plan's
   "ordered `fcmp` for `<`, `<=`, `>`, `>=`" is wrong for `>` and `>=`: they
   need `ugt`/`uge` (unordered-or-greater), `<`/`<=` `olt`/`ole`, `==` `oeq`,
   `!=` `une`.
2. `typeName` of a float is `""`, not `"float"`.
3. `any` equality and map keys are `Double.equals`: NaN equals NaN (all NaNs
   one key), `0.0` ≠ `-0.0`, Double never equals Integer/Long of the same
   value.
4. Unboxing an `any` to float goes through `Number.doubleValue()`: Integer
   and Long convert silently (also for `catch e: float` and float parameters
   of module functions given an `any`), anything else is CCE to
   `java.lang.Number`; a missing map value or unset struct field is an NPE
   naming `Number.doubleValue()`.
5. `parseFloat` is Java's grammar, not `strtod`: `strtod` accepts `inf`,
   `infinity`, `nan`, `0x10` (hex without `p`) and stops at a suffix, all of
   which Java rejects (→ 0.0); Java accepts `d/f/D/F` suffixes and trims all
   chars ≤ U+0020 (including `\0`…`\x1f`), where `strtod` skips only
   `isspace`; an invalid string is `0.0`, but `parseFloat(null)` is an NPE.
6. `toInt(float)` and `math.floor/ceil` saturate and map NaN to 0 (a C cast
   is UB there).
7. Assigning an int to a float variable or global after its declaration is a
   bind error, but declarations, parameters of local functions, returns,
   struct fields, array elements, `push` and compound assignment widen;
   arguments to module (and `std/math`) functions do not widen.
8. Literals: only `digits.digits`; `Double.parseDouble` of the text, so
   overlong literals silently become `Infinity`/`0.0`.
9. `%` is `fmod` (sign of the dividend), `x % 0` / `x % 0.0` is NaN, `/ 0`
   with a float operand never throws.
