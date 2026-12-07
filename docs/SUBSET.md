# The SiyoLLVM subset

SiyoLLVM compiles a subset of Siyo (as accepted by SiyoCompiler 0.9.0) to
textual LLVM IR and, with clang, to a native executable. Programs outside the
subset are rejected at compile time. SiyoLLVM never falls back to a different
meaning, and never emits code with undefined behaviour for a program it
accepts.

The reference semantics are those of `siyoc run` (the JVM backend) at
SiyoCompiler `02c226298296fb4379f7251a9dfba19b7e887f3d`. Every program in
`examples/` and `src/test/resources/native/`, and every multi-file program in
`src/test/resources/modules/` (a directory per case, run from its `main.siyo` in a fresh directory holding a copy of the case's `files/`, with the lines of `main.args` as its arguments, under `LC_ALL=C` or the locale named in `main.locale`), is checked against it byte for
byte.

## Accepted

| Area | Accepted |
|---|---|
| Types | `int` (32-bit), `long` (64-bit), `float` (Java's `double`, IEEE binary64; see [Floats](#floats)), `bool`, `string`, arrays of these (`int[]`, `Array<string>`, `any[]`, and nested arrays written as unannotated literals such as `[[1, 2], [3]]`), structs, maps (`Map<K, V>`, `map`), `any` (`object`) holding one of those or null |
| Literals | int, long (`5L`, or an int literal too large for `int`), float (`digits.digits` only, e.g. `1.5`, `0.1`, `00012.50`: the value is Java's `Double.parseDouble` of the text, so an overlong literal is silently `Infinity` or `0.0`; `-0.0` is unary minus on `0.0`), `true`/`false`, strings (escapes `\n \t \r \\ \" \0 \$ \{ \}`, triple-quoted strings), `null` |
| Variables | `mut`/`imut` locals and parameters; file-level globals |
| Arithmetic | `+ - * / %` on int, long and float, and mixed (the narrower operand widens: int < long < float; I2D is exact, L2D rounds to nearest). On floats: `/ 0.0` and `/ 0` give `Infinity`/`-Infinity`/`NaN` and never throw; `%` is C's `fmod` (Java's DREM: sign of the dividend; `x % 0.0` is `NaN`) |
| Bitwise | `& \| ^ << >>` and unary `~` on int; `& \| ^` on bool |
| Comparison | `== != < <= > >=` on int/long/float (mixed allowed; with a NaN operand `==`, `<`, `<=` are false and `!=`, `>`, `>=` are true, as the reference's DCMPG makes them; `0.0 == -0.0`); `== !=` on bool; `== != < <= > >=` on string (ordering is Java's `compareTo`, over UTF-16 code units) |
| Logic | `&&`, `\|\|` (short-circuit), `!` |
| Strings | `+` joining a string with an int, long, float (Java's `Double.toString`), bool or string (either side, so `1 + 2 + "x"` is `3x`); interpolation `"$x"`, `"${e}"`; `s += v`; `toString(x)` on every accepted type; `s[i]` (Java's `charAt`, as a one-unit string) |
| Unary | `+`, `-` on int and float (`-0.0` is negative zero) |
| Assignment | `=`, `+= -= *= /=` |
| Control flow | `if`/`else` statements, `while`, `do … while`, `for` (three-part form), `for x in …` over an array (including `range(a, b)` and `split(s, d)`), a string (its UTF-16 units) or a map (its keys), `break`, `continue`, `return` |
| Exceptions | `throw v` of any accepted value (an int, long or bool is boxed); `error(msg)`, which throws its argument; `try { … } catch e { … }` statements, nested anywhere (in loops, in other try and catch bodies), with `break`, `continue` and `return` inside both bodies; the catch variable untyped (`any`) or typed `catch e: int` / `long` / `float` / `bool` / `string` / `any` (a checked cast, as for an `any` read); `try` expressions (`imut v = try { parseLong(s) } catch e { 0L - 1L }`) as a statement, a declaration's or assignment's value, a condition, a returned or thrown value, or the first argument of a function or `toString` (also nested: `imut s = f(g(try { … } catch e { … }))`) |
| Arrays | literals (`[1, 2]`, `["a"]`, `[[1], [2]]`; an empty literal `[]` typed by its declaration, `mut xs: int[] = []`); as variables, globals, parameters, return values, elements of other arrays, `any` values, thrown values, catch variables (`catch e: int[]`) and `try` expression values; `xs[i]` (also on an `any` holding an array, as the JVM backend's checkcast to `List`), `xs[i] = v` and `xs[i] += v`; `len(xs)`, `push(xs, v)`, `pop(xs)`, `removeAt(xs, i)` and their method forms (`xs.push(v)`); printing, `toString`, interpolation (`"$xs"`), `+` with a string when the array is held in an `any`; `==`/`!=` between an `any` holding an array and any value (`List.equals`); `range(a, b)` and `split(s, d)`, which make new arrays; `for x in xs` (the binder's desugaring into `len` and indexing) |
| Structs | `struct` declarations; literals (`Point { y: 2, x: 1 }`, fields in any order, some left out); field reads `p.x` (also nested, `b.p.x`, and on array elements, `ps[0].x`), writes `p.x = v` and compound writes `p.x += v`; struct values as variables, globals, parameters, return values, array elements, fields of other structs, `any` values, thrown values and catch variables (`catch e: Point`); printing, `toString`, interpolation; `==`/`!=` against `null` or an `any` (between two values of struct type it is a bind error on the reference, `Binary operator '==' is not defined for types <class codeanalysis.SiyoStruct> and <class codeanalysis.SiyoStruct>`, and so here too; hold one in an `any` to compare); fields of the types above; `typeName(x)`; a field write used as a value (`println(p.x = 5)` prints 5) |
| Maps | literals `{"a": 1, 2: true}` with keys and values of every accepted type, `{}` typed by its declaration (`mut m: Map<string, int> = {}`), and `map()`; as variables, globals, parameters, return values, array elements, struct fields, map values (`Map<string, Map<string, int>>`), `any` values (read back with a checked cast to `codeanalysis.SiyoMap`) and thrown values; `m[k]` (null for a missing key), `m[k] = v`, `m[k] += v`; the methods `m.get(k)`, `m.set(k, v)`, `m.has(k)`, `m.remove(k)`, `m.size()`, `m.keys()`; `len(m)`; `for k in m` (over a snapshot of the keys, `$mapKeys`); printing, `toString`, interpolation; `==`/`!=` between an `any` and a map (identity, as `SiyoMap` does not override `equals`; between two values of map type it is a bind error on the reference); `typeName(m)` is `""`. A read through a map whose value type is not declared (`imut m = {"a": [1]}`) is an `any`, so `push(m["a"], 2)` is rejected as for any other `any` (and `m["a"] + 1` unboxes it, see the `any` row); declare the map's type (`Map<string, int[]>`). A map held in a local whose type is inferred from a struct field (`imut accounts = book.accounts`, where `accounts: Map<string, Account>` is a field of `Book`) has `any` values: a struct read from it is an `any` to the binder even when declared (`imut a: Account = accounts[k]`), so are its fields. Field reads, writes and arithmetic on them (`a.count += 1`, `a.net = a.net + amt`, `a.count > 1`) work through the checks of the `any` row, and writes are seen through the map; a method call on it (`a.show()`) is rejected, as the reference fails at run time with `java.lang.RuntimeException: No matching method: codeanalysis.SiyoObject.show with 0 args`. Workarounds for a method call, and for an operator between two such fields (`a.credits + a.debits`, both `any`: a bind error on the reference, see Rejected): declare the local's type (`imut accounts: Map<string, Account> = book.accounts`), read through the field (`book.accounts[k]`), or pass the struct to a function with an `a: Account` parameter, whose field reads and writes are typed (the struct is shared, so writes are seen through the map) |
| `impl` methods | `impl Point { … }` blocks: instance methods (first parameter `self`) called as `p.m(a)` (also on array elements, `ps[0].m()`, and on call results, `Point.new(1, 2).m()`), static methods called as `Point.new(1, 2)`; each is a function named `Point.m` taking `self` first, with the parameter and return types above; methods calling each other on `self`, recursion, throwing to the caller. Method calls work only where the binder can tell which struct the receiver is: a variable initialised from a call or a literal, a field, an array element, a for-in variable or a catch variable (`catch e: Point`). Where it cannot (`mut q: Point = null` then `q = mk()`, or `mut q: Point = a` with `a: any`) the call binds as Java dynamic dispatch and is rejected with `method calls on a struct whose type the binder cannot tell are not supported` |
| Enums | `enum Color { Red, Green = 5, Blue }`: each member is an `int` constant (`Color.Red` is 0; a member without a value is the previous one plus 1, so `Blue` is 6; negative values allowed), usable wherever an int is: comparisons, conditions, arithmetic, arrays, struct fields, `any` values. An enum's name is not a type on the reference (`c: Color` is a bind error, `Type 'Color' does not exist`), nor is it a value (`Color` alone: `Name 'Color' does not exist`); `typeName(Color.Red)` is `""` |
| `any` | declared as a variable, parameter or return type; an int, long, float, bool, string or null stored into it by declaration (`mut a: any = 5`) or argument, and a string or null also by assignment or `return`; read back into an `int`, `long`, `bool` or `string` variable, parameter or return value with a checked cast, into a `float` through `Number.doubleValue()` (a boxed int or long converts; anything else is a `ClassCastException` to `java.lang.Number`); printed, `toString`, joined with `+` to a string; `==`/`!=` against any value (Java's `Objects.equals`). At the use sites below an `any` gets the check the JVM backend makes there: an operand of `+ - * / %` or `< <= > >=` beside an `int` (either side, also `n += a` on an int variable) is unboxed as `Integer` (a `Long` or `String` raises ClassCastException), beside a `long` through `SiyoRuntime.unboxLong`, which also takes an `Integer`; a string parameter of `parseInt`, `contains`, `indexOf`, `startsWith`, `endsWith`, `replace`, `substring`, `trim`, `toUpper`, `toLower`, `ord` and `split` is cast to `String` (`parseInt(null)` is 0); `len(a)` is `SiyoRuntime.lengthOf` (0 for null; a string's, array's, map's or struct's size; `codeanalysis.SiyoThrow: len is not defined for Integer` for an int, `Long`, `Boolean`); `for x in a` walks a map's keys, an array's elements, nothing for null (anything else fails as `len` or as the checkcast to `List`). This covers fields of a struct read from an `any` (`imut p: Point = a` then `p.x + 1`, `p.x += 1`) and elements of an `any` array (`xs[1] + 1`) |
| Functions | top-level and nested (non-capturing) functions taking and returning the types above; recursion, mutual recursion, any declaration order |
| Builtins | `print(x)`, `println(x)`, `toString(x)` for every accepted type (`any`, arrays, structs and maps included); `typeName(x)`; `len`, `push`, `pop`, `removeAt` on arrays; `len` and `map()` for maps; `len` of an `any`; `range(a, b)`; on strings `len`, `s[i]`, `split`, `substring`, `contains`, `indexOf`, `startsWith`, `endsWith`, `replace`, `trim`, `toUpper`, `toLower`, `ord`, and `chr(int)`; `parseInt`, `parseLong`, `parseFloat`, `toInt(string)`, `toInt(long)`, `toInt(float)`, `toLong(int)`, `toFloat(int)`, `toDouble(int)` (see [Floats](#floats)) |
| Modules | `import "x"`, `import "lib/x"`, `import "x" as y` of user modules, resolved by the binder exactly as `siyoc` resolves them, from the main file's directory: `x.siyo` beside the importing file, then `x/index.siyo`, `x/x.siyo`, then the working directory. Each module's functions (`x.f()`, or `y.f()` under an alias), globals (`x.n`, read and written), structs, enums and `impl` methods (by their bare names, `Point.new(1, 2)`) are usable by the importer. A module imported several times, by several files or under several names, is one module with one set of globals. Two modules may declare functions and globals of the same name; each call reaches its own module's function. Code in a module is checked against the subset like the main file's, and diagnostics in it name it relative to the main file's directory (`lib/util.siyo(3, 11): …`); a missing module is the binder's diagnostic at the importing `import`. Limitation: an array returned from another module's function has `any` elements (the qualified symbol keeps the return type but not the element type), which the use-site checks of the `any` row cover (`parseInt(f[1])`, `len(f[3])`, `toUpper(f[0])`), but `f[0] < s` fails verification on the reference and is rejected; workaround: `imut s: string = f[1]`. A module that fails to bind is reported first (`lib.siyo(3, 12): Name 'undefinedName' does not exist`); its importers then also report its names as missing (`Type 'Box' does not exist`, `Name 'lib' does not exist`). Those follow from the first error and go away with it. Two imported modules that declare structs of the same name are not diagnosed: as on the reference's binder, the last import's struct wins (a struct is identified by its bare name), and which declaration the importer sees depends on import order |
| Standard library | `import "std/io"`, `"std/os"`, `"std/strings"`, `"std/math"` (aliases too), SiyoLLVM's own modules with SiyoCompiler 0.9.0's public signatures (see [Standard library](#standard-library)): `io.readFile`, `readLines`, `writeFile`, `appendFile`, `exists`, `isFile`, `isDir`, `listDir`, `mkdir`, `delete`, `eprintln`; `os.args`, `env`, `exit`, `cwd`; `strings.join`, `repeat`, `padLeft`, `padRight`, `trimStart`, `trimEnd`, `lastIndexOf`, `chars`, `lines`, `isInt`; `math.sqrt`, `floor`, `ceil`, `abs`, `min`, `max` (not `pow`) |
| Entry | each imported module, dependencies first (the binder's registry order, as the JVM's class initialisation runs them), has its file-level globals initialised and then its own `init()` run; then the main file's globals are initialised in source order, then its `init()` runs, then `main()`; `init` and `main` optional, with no parameters and no return value. An exception escaping a module's globals or `init()` ends the program before `main` with `java.lang.ExceptionInInitializerError` and exit status 1, as the JVM's failed class initialiser does |

## Rejected

Each produces `file(line, col): [llvm] <construct> is/are not supported by SiyoLLVM`
and exit status 1, with no output file. This holds anywhere in the file:
in functions that are never called, and in code after a `return`.

sets (`#{…}`, `set()`, `for … in` over a set); the `SiyoMap` methods other than
`get`, `set`, `has`, `remove`, `size` and `keys` (`values`, `increment`,
`getInt`, `getLong`, `getStr`, `getBool`: `map method <name>() is not
supported`); index assignment, `push`, `pop`
and `removeAt` through an `any` value (`push(a[0], 1)` where `a` is
`any[]`: the reference uses `invokeinterface`, which raises
`IncompatibleClassChangeError` for a non-list; SiyoLLVM does not reproduce
that error); `sort`, `map`, `filter`, `reduce` and `forEach` (they take
lambdas); `for … in` over a set or a channel; sum types,
interfaces (so `impl Named for Point` is a bind error, `Type 'Named' does not exist`), actors (even when declared but unused);
fields of a type outside the subset (sets, …); `match` and `if` expressions; lambdas, closures and nested
functions that capture locals; generic functions; a `try` expression
anywhere else, or one whose body ends in a call with no value
(`try { println(x) } catch e { … }`; the reference fails to compile it).
Where the reference evaluates a `try` expression on a non-empty operand
stack, it fails with `VerifyError`: the right operand of an arithmetic or
comparison operator, `x += try …`, an argument of `print`/`println`, a
string builtin's argument after the first, an argument after a function's
first. Some other positions work on the reference: a left operand, the
right operand of `&&`/`||`, a string builtin's first argument and
`error()`'s argument. SiyoLLVM rejects those too, for now. Also rejected:
a catch variable of a type outside the subset; casts; `import java` (in the main file before binding; in a module, its Java calls are rejected); the std functions SiyoLLVM does not implement (`io.walk`, `io.readBytes`, `io.writeBytes`, `io.copyFile`, `strings.builder`, `math.pow`: `[llvm] std/io.walk() is not supported by SiyoLLVM`) and the other std modules (`std/json`, `std/time`, …: `Module 'std/json' not found`); a module that imports its importer (the binder's circular import diagnostic); two different files that `siyoc` would give the same JVM class name, which it derives from the import string (`import "util"` reaching both `util.siyo` and `lib/util.siyo`: `[llvm] two modules named Util (util.siyo, lib/util.siyo) are not supported by SiyoLLVM`), and one file imported under two class names (`"lib/util"` and, from `lib/`, `"util"`); an import the binder gave up on without a diagnostic (a directory named `x.siyo`: `[llvm] module 'x' could not be compiled (x.siyo)`); in a module, the type declarations rejected in the main file (sum types, interfaces, actors), reported against the module's file; scope/spawn/send; `len` of anything but
a string, an array, a map or an `any`; every builtin not listed above;
`main`/`init` with parameters or a return value. A `try` expression is
rejected as an array element, an index, an assigned element or a pushed
value (the reference's operand stack is not empty there).

Uses of an `any` the reference cannot run stay rejected: ordering against a
string (`a < "b"`, also a cross-module `f[0] < s`: the reference unboxes
both sides to int and fails with `VerifyError`; `operator LessThan on any
and string`); `a += 1` on an `any` variable, and generally assigning an int,
long or bool to an `any` variable after its declaration or returning one from
a function returning `any` (`VerifyError`; `assignments of int to any`);
`parseLong(a)` (pushed unchecked, `VerifyError`) and `toInt(a)` (bound as
`toInt(float)`, `VerifyError`; `arguments of type any to toInt()`); a method call on a struct read from an `any` (`p.sum()`,
`a.show()`: `No matching method: codeanalysis.SiyoObject.sum with 0 args` at
run time). `a op b` with both operands `any` (`p.x * p.y`), `a.x` directly on
an `any` and `a["k"]` are bind errors on the reference and here (`Binary
operator '*' is not defined for types <class java.lang.Object> and <class
java.lang.Object>`, `Type <class java.lang.Object> does not have members`,
`Cannot convert type <class java.lang.String> to <class java.lang.Integer>`).
Uses not established on the reference are rejected too: an `any` with a
bitwise or shift operator, `&&`/`||`, `!`, as a condition (`if a`), or as an
int or long argument of a builtin (`substring(s, a, 2)`, `chr(a)`,
`toLong(a)`, `toFloat(a)`, `toDouble(a)`).

Float constructs the reference runs oddly stay rejected: assigning a float to
an `any` variable after its declaration or returning one from a function
returning `any` (`VerifyError` on the reference; `assignments of float to
any`, `returning float from a function returning any`); `push(xs, 1.5)` onto
an array not known to hold floats or `any` values (the reference puts a
`Double` into an `int[]` unchecked; `push() of a float onto an array not
known to hold floats or any values`). An array is known to hold floats or
`any` values when it is such a literal, a variable declared `float[]`/`any[]`
(or `Array<float>`, …) or from such a literal, or an expression whose
declared type the binder records: a struct field declared so (`s.xs`, where
`s` is a struct-literal `imut` local, a typed local or parameter, a nested
field `o.i.xs` or an element of a declared `S[]`), a call to a function
declared `-> float[]`, an element of a declared `Array<float[]>`, a value of
a declared `Map<string, float[]>`, or `pop` of one of those. A field of a
struct in an inferred `mut` local (`mut s = S { … }`) or of an element of an
inferred array of structs (`imut rs = [S { … }]`, `rs[0].xs`) is not
followed: declare the type (`mut s: S = …`, `imut rs: S[] = …`) or copy the
array into a typed local, `imut xs: float[] = s.xs; push(xs, 2.5)`, which
pushes onto the same array (`s.xs` sees it). `toInt(a)` of an `any` (above);
`math.pow` (below). The forms the reference does not parse or bind are its
errors here too: `1e3`, `.5`, `1.`, `1.0f`, `0x1p3`, `1_000.5` (parse
errors), `1.5L`, `%=`, a float in a bitwise operator or as a condition,
assigning an int to a float variable or global after its declaration
(`Cannot convert type <class java.lang.Integer> to <class
java.lang.Double>`), and an int argument to a float parameter of a module
function, `std/math` included (`math.sqrt(2)`: `Parameter 'n' expects type
<class java.lang.Double> but was given …`; write `math.sqrt(2.0)` or
`toFloat(2)`).

## Runtime behaviour

- `int`/`long` arithmetic wraps (two's complement), as on the JVM.
- `MIN / -1` is `MIN` and `MIN % -1` is `0`, as on the JVM.
- Shift counts are masked to the low 5 bits; `>>` is arithmetic.
- Division or remainder by zero raises
  `java.lang.ArithmeticException: / by zero`.
- Exceptions: `throw v` and `error(v)` raise `v` itself; runtime errors raise
  the Java exception the JVM would (the messages are listed below). A raise
  goes to the innermost enclosing `catch` in the function, or else leaves the
  function and the next caller's, up to `main`; the rest of the expression
  being evaluated is skipped (later arguments, the right operand, the call
  itself). The catch variable receives the thrown value itself, or for a
  runtime error its message (`/ by zero`, `Range [2, 9) out of bounds for
  length 3`, `For input string: ""`, …), or the exception's simple class name
  when it has no message (`NullPointerException`), as the JVM's
  `SiyoRuntime.errorPayload` does. A typed catch variable that does not match
  the payload raises `ClassCastException` (or `NullPointerException`) from
  the catch block, to the enclosing handler. An exception that leaves a
  global initialiser, `init()` or `main()` is uncaught: stdout is flushed,
  stderr gets `codeanalysis.SiyoThrow: <value>` (the value as
  `String.valueOf` writes it, `null` for null) for a throw or `error()`, or
  `<java class>: <message>` for a runtime error, and the program exits with
  status 1; no later global, `init()` or `main()` runs. There is no
  `setjmp`/`longjmp`: a raise records a pending exception and returns, and
  the code checks for it after every call that can raise.
- A `try` expression's value is the last expression of the body that ran;
  a body ending in a statement (or in `throw`) gives null. The value is
  narrowed to the expression's type (that of the try body's last expression,
  else the catch body's, else `any`) as for an `any` read, after the try:
  `try { parseLong(s) } catch e { "none" }` raises `ClassCastException` to
  the enclosing handler when `s` does not parse, an int catch value widens
  to a long, and a null read into an `int` raises
  `java.lang.NullPointerException: Cannot invoke "java.lang.Integer.intValue()"`.
- Stack exhaustion prints `java.lang.StackOverflowError` to stderr and exits
  with status 1; it cannot be caught (see Deviations). The program runs on a thread whose stack SiyoLLVM sizes
  itself (16 MiB), and every function checks the stack pointer against a
  limit 256 KiB above the bottom of that stack, so the check does not depend
  on argv, the environment or `ulimit -s`.
- Strings are UTF-8 bytes with an explicit length: embedded `\0` is printed
  and compared like any other byte. Output is always UTF-8 bytes, whatever
  the locale (the JVM reference also writes UTF-8 under `LC_ALL=C`).
- Memory is reclaimed by a non-moving mark-sweep collector in the runtime
  (conservative roots: the program thread's stack and registers, the
  executable's data and bss, the pending exception): a string, array,
  struct or map is freed once nothing reachable refers to it, cycles
  included, and objects never move, so no value can be used after it is
  freed. A collection runs when the bytes allocated since the last one reach
  4 MiB or the bytes live after it, whichever is more; `SIYO_GC_STRESS=<n>`
  (a positive decimal) also collects every n allocations, a test and debug
  mode. A word that merely looks like a heap address keeps its block alive
  (conservative scanning), which can retain extra memory but is never
  unsafe. Collections stop the program while they run (stop-the-world, on
  the one program thread). Everything still reachable stays in memory: for
  example, a file read with `readLines` or `readFile` stays live while its
  lines or text are referenced, so peak memory grows with the input that a
  program keeps. Heap blocks come in size classes from 16 bytes to 32 KiB,
  carved from shared 64 KiB pages that are mapped 1 MiB at a time; only a
  block of 32 KiB or more (request + 1 slack byte over 32 KiB) gets a kernel
  mapping of its own. A program therefore holds about one mapping per MiB of
  small-block heap (at most one per 64 KiB page in use, once freed pages
  leave holes) plus one per live large block; Linux limits a process to
  `vm.max_map_count` mappings (65 530 by default), so tens of thousands of
  live blocks of 32 KiB or more can end in `OutOfMemoryError` with memory to
  spare. `heap_peak_kb` counts whole blocks (a 2.1 KB string takes a
  2560-byte block) and whole 4 KiB pages of large blocks. Each block carries at least one
  spare byte past the requested size, so a pointer just past an object's end
  still keeps that object alive. Programs cannot observe block sizes; they
  show only in `heap_peak_kb`. `s += x` and `a + b`
  append in place into a growing buffer when `a` is the newest string built
  on it, so building a string by repeated appends costs memory linear in its
  final size (100 000 appends: about 8 MB peak RSS). Other operations each
  allocate their result, which the collector frees once it is dropped.
  `substring`, `s[i]` and the other index-based builtins index ASCII
  strings directly. On a non-ASCII string they turn a UTF-16 index into a
  byte offset by walking the string: an index below 64 walks from the start;
  a larger one walks from a cached checkpoint (the byte offset of every 64th
  unit, built as far as the furthest index asked for), so a per-character
  loop over a long non-ASCII string is linear. The cache is a 64-slot
  direct-mapped table keyed by the string's header and is emptied at every
  collection, so a loop pays one rebuild up to its current position after
  each collection (O(1) amortized per operation at the default trigger);
  under `SIYO_GC_STRESS=1` (a collection on every allocation) indexing is
  quadratic again, and two long strings whose headers share a slot, indexed
  alternately, rebuild from the start on every operation. No operation walks
  more than it did before the cache. With `SIYO_RT_STATS=1` in the environment, the program writes
  `siyo-rt: collections=<c> heap_peak_kb=<h> rss_peak_kb=<r> index_scan_units=<u>` to stderr at
  exit, whichever way it exits, as the last stderr line (`collections` is the
  number of collections run, `heap_peak_kb` the peak of the bytes in
  allocated heap blocks, garbage not yet swept included, array and map
  backing stores included; `rss_peak_kb` is the process's peak resident set, `VmHWM` from
  `/proc/self/status`, else `getrusage`'s `ru_maxrss`, which Linux carries
  over from the parent across `fork` and `execve`; `index_scan_units` is the
  number of UTF-16 units walked, in all, to turn string indexes of non-ASCII
  strings into byte offsets, building and extending the cached checkpoints
  included, a deterministic measure of indexing work).
- An array's items are one block that
  doubles when full (at least 4; into a new block, the old one left to the
  collector), so `push` is amortised constant time; an
  array literal starts with room for exactly its elements. Boxing an int in
  -128..127 returns a shared static box, as `Integer.valueOf` does, so
  storing small ints in arrays allocates nothing per element; other ints,
  longs and bools are boxed into a new 16-byte object each time.
- A global read before its initialiser has run holds the JVM default
  (`0`, `0L`, `false`, or null, which prints as `null`); `==` on strings is
  value equality with `null == null`. A null string reads as `null` in
  `+`, interpolation and `toString`, as on the JVM.
- `toString` and `+` write int and long in decimal and bool as
  `true`/`false`, as Java's `String.valueOf` does.
- `&&` and `||` evaluate their right operand only when needed.
- An `any` holding an int, long or bool holds it boxed, as `Integer`, `Long`
  or `Boolean` on the JVM: it prints and joins as the value would, and `==`
  is `Objects.equals`, so an `any` holding `5L` is not equal to `5`, and null
  equals only null. Reading an `any` into an `int`, `bool` or `string` needs
  a value of exactly that type; reading into a `long` also takes an int,
  which widens. Otherwise the program raises
  `java.lang.ClassCastException: class java.lang.Integer cannot be cast to class java.lang.String (java.lang.Integer and java.lang.String are in module java.base of loader 'bootstrap')`
  (with the classes involved). Null reads into a `string` as null and into an
  `int`, `long` or `bool` raises `java.lang.NullPointerException` (for `long`:
  `Cannot invoke "java.lang.Long.longValue()" because "value" is null`; for
  the literal `null` read into an `int`, as in `imut n: int = null` or
  `g(null)`: `Cannot invoke "java.lang.Integer.intValue()" because "null" is null`,
  `Boolean.booleanValue()` for `bool`).
- An array is a reference, as on the JVM: two variables, a parameter, a
  returned array and an element of another array can all name one array,
  and a change through any of them is seen through the others. Its items
  are `any` values (an int, long or bool boxed), like the `ArrayList<Object>`
  inside the JVM's `SiyoArray`; a read is narrowed to the type the binder
  gives it (an `int[]` element is an `int`; an element of an `any[]`, or of
  a row of a nested literal, is an `any`) with the checked cast of an `any`
  read, so a wrong type raises `ClassCastException` (an array is
  `class codeanalysis.SiyoArray … (codeanalysis.SiyoArray is in unnamed module of loader 'app'; …)`,
  and a non-array read as an array is `… cannot be cast to class java.util.List …`).
- `xs[i] = v` is `List.set`: its value is the element it replaced, narrowed
  to the type of `v` even when the value is not used, as the JVM backend
  does, so `a[0] = 5` on an `any[]` whose element 0 is a string stores 5
  and then raises `ClassCastException`.
- An index outside `0..len-1` (in `xs[i]`, `xs[i] = v`, `removeAt`), and
  `pop` of an empty array, raise
  `java.lang.IndexOutOfBoundsException: Index 5 out of bounds for length 3`
  (`Index -1 out of bounds for length 0` for `pop`); a catch variable gets
  `Index 5 out of bounds for length 3`. A null array (read from an `any`
  holding null, or a global before its initialiser) raises
  `java.lang.NullPointerException` (see Deviations).
- Arrays print as `SiyoArray.toString` writes them: `[1, x, null, [2, 3]]`,
  each element by `String.valueOf`, nested arrays recursively. An array that
  contains itself recurses until the stack runs out, as on the JVM, and the
  program stops with `java.lang.StackOverflowError` (not catchable; see
  Deviations). `==` between `any` values holding arrays compares the elements
  in order (`[1]` holding an int is not equal to `[1L]`).
- A struct is a reference, as on the JVM, where it is a `SiyoObject` (a
  `LinkedHashMap` of field names to values carrying the struct's name): two
  variables, a parameter, an array element and a field of another struct can
  all name one struct, and `p.x = v` through any of them is seen through the
  others. Its fields are kept in the order the literal wrote them, which is
  the order it prints in: `Point { y: 2, x: 1 }`, each value by
  `String.valueOf`, nested structs and arrays included. A field the literal left out reads as null
  and, once written, is added after the others. Field values are `any`
  values (an int, long or bool boxed); a read is narrowed to the field's
  declared type with the checked cast of an `any` read, and the binder gives
  a read the declared type only when it can tell which struct the target is
  (otherwise, as for a variable declared `p: Point` from an `any`, the read
  is an `any`). A null field read into an `int` or `bool` raises
  `java.lang.NullPointerException: Cannot invoke "java.lang.Integer.intValue()" because the return value of "java.util.Map.get(Object)" is null`
  (`Boolean.booleanValue()` for bool), also in `p.x += 1`, which reads the
  field (evaluating `p` twice) and then writes it. An `any` read as a struct
  is a checkcast to `java.util.Map`, except an argument of a struct
  parameter, which the reference casts to `java.util.LinkedHashMap`; a wrong
  type raises `ClassCastException` naming that class, and a struct read as
  something else names `codeanalysis.SiyoObject`. `==` between `any` values
  holding structs is `AbstractMap.equals`: the same field names with equal
  values, in any order, whatever the struct names (`Point { x: 1 }` equals
  `Other { x: 1 }`). `typeName(x)` is a struct's name, and `""` for any
  other value. A struct that contains itself prints until the stack runs
  out (`java.lang.StackOverflowError`, as for arrays).
- A map is a reference too, as on the JVM, where it is a `SiyoMap` over a
  `LinkedHashMap`: keys and values are `any` values (an int, long or bool
  boxed), kept in insertion order, which is the order `m.keys()`, `for k in
  m` and printing (`{b: 3, a: 1}`, each key and value by `String.valueOf`)
  follow. Setting a key that is present keeps its place; removing a key and
  setting it again appends it. Keys compare as `Objects.equals` does: `1`
  and `1L` are different keys, equal strings are one key however they were
  built, `null` is a key like any other, arrays compare by elements and
  structs by fields; a map key is only equal to itself. A missing key reads
  as null (`m.has(k)` tells a missing key from a null value); read into an
  `int` or `bool` it raises `java.lang.NullPointerException: Cannot invoke "java.lang.Integer.intValue()" because the return value of "codeanalysis.SiyoMap.get(Object)" is null`
  (`get(String)` for `m.get(k)` with a string key, the overload the binder
  picks; into a `long`, `… "java.lang.Long.longValue()" because "value" is
  null`), also in `m[k] += 1`. A value of the wrong type raises
  `ClassCastException`. `for k in m` iterates over a fresh array of the keys
  taken when the loop starts, so keys set or removed in the body do not
  change which keys it visits. `len(m)` of a null map is 0; every other use
  of a null map raises `NullPointerException` (see Deviations). The table
  doubles when full (into new blocks, the old ones left to the collector),
  and removed entries are dropped then.
- `for x in xs` is the binder's index loop: it walks the array the
  expression named when the loop began (assigning the variable another
  array does not change that), and reads `len` before every iteration, so
  elements pushed during the loop are visited, a `pop` ends it early and
  removing the current element skips the next one, as on the JVM. The loop
  variable is read with the checked cast of an element read. Over a string
  it walks UTF-16 units, each a one-unit string (half of a pair is a lone
  surrogate).
  The loop variable is typed `any` there, as in the reference; `len(c)` and
  the string builtins take it through the checks of an `any` use.
- `range(a, b)` is a new array of the ints `a` to `b - 1`, each boxed (only
  -128..127 come from the static cache), allocated up front: `range(0, 100000)`
  takes about 2.4 MB before allocator overhead. It is empty when `a >= b`, including reversed bounds.
- `split(s, d)` is the reference's `s.split(Pattern.quote(d), -1)`: a
  literal split (`.`, `|`, `*`, `[x]` are plain text) that keeps trailing
  empty strings. A string without the delimiter gives `[s]`, so `split("", ",")`
  is `[""]` (length 1; it prints as `[]` like an empty array). An empty
  delimiter splits between every two UTF-16 units and after the last, not
  before the first: `split("abc", "")` is `[a, b, c, ""]` and splits surrogate
  pairs. A delimiter containing a surrogate matches by code point, as
  `java.util.regex` does, so a lone half never matches half of a pair. Every
  part is a new string.
- `s[i]` is `charAt`: one UTF-16 unit as a string, so half of a surrogate
  pair is a lone surrogate. Out of range it raises
  `java.lang.StringIndexOutOfBoundsException: Index 5 out of bounds for length 5`
  (a catch variable gets the message). Like `substring`, it scans a
  non-ASCII string from the start.
- String lengths and indexes count UTF-16 code units, as on the JVM:
  `len("çağ😀x")` is 6. `substring` may split a surrogate pair; each half is
  then a lone surrogate (printed as `?`), and joining the halves again, with
  `+` or by `replace` removing what lies between them, gives back the
  character. `indexOf`, `contains`, `startsWith`, `endsWith` and `replace`
  match lone halves against pairs as Java does; `replace` with an empty
  target inserts the replacement between every code unit.
- `substring` out of range raises
  `java.lang.StringIndexOutOfBoundsException: Range [b, e) out of bounds for length n`;
  `ord("")` raises `java.lang.StringIndexOutOfBoundsException: Index 0 out of bounds for length 0`.
- `chr(c)` is Java's `Character.toString(int)`: one code point, so
  `chr(128512)` is `😀` (two code units) and a surrogate code point gives a
  lone surrogate; outside `0..0x10FFFF` it raises
  `java.lang.IllegalArgumentException: Not a valid Unicode code point: 0x…`.
  `ord(s)` is the first UTF-16 code unit.
- `trim` strips code units up to U+0020 (`\0` and tabs included) at both
  ends, and nothing else.
- `parseInt` and `toInt(string)` return 0 for anything `Integer.parseInt`
  rejects (empty, a lone sign, spaces, overflow, null); `parseLong` raises
  `java.lang.NumberFormatException: For input string: "…"` instead (for null:
  `Cannot parse null string`). Both accept an optional `+`/`-` and the
  Unicode decimal digits of the BMP that Java 21 accepts (`"٣٤"` is 34).
- `toInt(long)` keeps the low 32 bits; `toLong(int)` widens.
- Floats: see [Floats](#floats).
- `toUpper`/`toLower` map each code point with glibc's `towupper`/`towlower`
  in the `C.UTF-8` locale (whatever the program's locale), plus Java's
  `ß` → `SS` (toUpper) and `İ` → `i̇` (toLower). ASCII letters, lone
  surrogates and those two special cases are mapped without the locale. Any
  other non-ASCII code point needs it: if `C.UTF-8` cannot be loaded, the
  program stops with `SiyoLLVM runtime: toUpper/toLower of non-ASCII text
  needs the C.UTF-8 locale, which is not available` on stderr and exit status
  1, after flushing stdout, instead of leaving the text unmapped. (The glibc
  2.43 SiyoLLVM is tested on loads `C.UTF-8` even with `LOCPATH` at an empty
  directory, so there this path is reached only by a test build of the
  runtime; see `RuntimeBuildNativeTest`.)
- A null string (a global read before its initialiser) passed to a string
  builtin or ordered with `<` etc. raises `java.lang.NullPointerException`.

## Floats

`float` is Java's `double` (IEEE 754 binary64), with the reference's
semantics; every case under `src/test/resources/native/float_*` and
`modules/modules_float` is checked against it byte for byte, also built at
`-O0` and `-O2` (`FloatOptLevelsNativeTest`) and under the collector's stress
mode. The probe matrix is `docs/evidence/f6-float/probe-matrix.md`.

- **Arithmetic** is plain IEEE (`fadd`/`fsub`/`fmul`/`fdiv`, no fast-math
  flags, so nothing is contracted or reassociated); `%` is an exact `fmod` in
  the runtime (the result has the dividend's sign; `x % 0.0`, `inf % y` are
  `NaN`; `x % inf` is `x`). Division never throws.
- **Widening** follows the reference, which is uneven: an int or long widens
  to float in a mixed operation or comparison, in a declaration
  (`mut f: float = 3`, `= 3L`), an argument of a function of the same file,
  a `return`, a struct literal or field write, an element write, `push` and
  compound assignment (`f += 1`); but a plain assignment of an int to a float
  variable or global after its declaration, and an int argument to another
  module's float parameter, are bind errors.
- **Comparison** is the reference's DCMPG: with a NaN operand `>` and `>=` are
  true (as `!=`), `==`, `<`, `<=` false; `0.0 == -0.0`.
- **Printing** (`println`, `toString`, `+` with a string, interpolation) is
  Java 21's `Double.toString`: the shortest decimal that rounds back,
  `1.0E7`/`1.0E-5` style outside `[10^-3, 10^7)`, `NaN`, `Infinity`,
  `-Infinity`, `-0.0` (checked over 6321 generated values, and 2 million
  random ones during development). `typeName` of a float is `""`, as on the
  reference.
- **Conversions:** `toInt(f)` is Java's `(int)` cast (D2I): toward zero, `NaN`
  is 0, beyond the int range (and ±`Infinity`) saturates to
  `2147483647`/`-2147483648`. `toFloat(i)` and `toDouble(i)` take an int
  (I2D, exact); there is no long → float builtin (`toFloat(5L)` is a bind
  error on the reference; declare `imut d: float = l`) and no float → long
  one. `parseFloat(s)` is `Double.parseDouble` after Java's `trim` (every
  char up to U+0020), with `0.0` for anything Java rejects: it accepts signs,
  exponents, `.5`, `5.`, a `d`/`f`/`D`/`F` suffix, hex with a `p` exponent,
  `Infinity` and `NaN`, and rejects `inf`, `nan`, `0x10`, `1_000`, `1,5`;
  results are correctly rounded. `parseFloat(null)` raises
  `java.lang.NullPointerException: Cannot invoke "String.trim()" because "in"
  is null`, unlike `parseInt(null)` (0).
- **`any`, maps and exceptions:** a float in an `any` is a boxed `Double`.
  `==` on `any` values and map keys use `Double.equals`: `NaN` equals `NaN`
  (every NaN is one key), `0.0` and `-0.0` differ, a `Double` never equals an
  `Integer` or `Long` of the same value (`1`, `1L` and `1.0` are three keys).
  Reading an `any` as a float goes through `Number.doubleValue()`, so a boxed
  int or long converts (also for `catch e: float`, and for a float parameter
  given an `any`); a missing map value or unset struct field read as a float
  raises `NullPointerException` naming `Number.doubleValue()`, as on the
  reference. `any + 1.5` unboxes the `any` as a number; a boxed float beside
  an int or long raises `ClassCastException` (`Double` to `Integer`/`Long`).
  `throw 1.5` and uncaught `codeanalysis.SiyoThrow: 1.5` as on the reference.
  A `try` expression whose body and catch values mix float with int or long
  takes the body's type: `try { 1 } catch e { 2.5 }` is an int, `try { 1.5 }
  catch e { 0 }` a float. The catch value is boxed and read back as the body's
  type, so an int or long catch value of a float `try` converts (`0.0`), and a
  float catch value of an int or long `try` raises `ClassCastException`
  (`Double` to `Integer`/`Long`) when the catch runs, as on the reference.
- **Arrays and structs:** `float[]`, nested float arrays, `Map<K, float>`,
  `Map<float, V>` and float struct fields, globals and module members work as
  for the other value types.

## Standard library

SiyoLLVM ships `std/io.siyo`, `std/os.siyo`, `std/math.siyo` and `std/strings.siyo`
(`src/main/resources/std/`) in its jar, where the binder's classpath lookup
finds them as `classpath:std/<name>.siyo`. They have the public signatures of
SiyoCompiler 0.9.0's std modules, but SiyoLLVM's own bodies:

- `std/strings` is plain Siyo, compiled like any module, written to give the
  reference's results (`builder()`, a Java `StringBuilder`, is rejected). Its
  bodies follow the algorithms of the reference std's `strings` (SiyoCompiler
  0.9.0's `src/main/resources/std/strings.siyo` and its Java helpers), with
  string `+` in place of `StringBuilder`; they must be checked again when the
  reference is updated, as must `Frontend`'s copy of siyoc's
  `moduleClassName`.
- In `std/io`, `std/os` and `std/math` every body is a stub. A call to one is
  a call into the C runtime (`siyo_rt_io_*`, `siyo_rt_os_*`,
  `siyo_rt_math_*`) or an LLVM intrinsic (`llvm.sqrt.f64`), chosen by the
  module's identity, the function's name and its arity
  (`siyollvm.ir.Intrinsics`); a stub with no native implementation is
  rejected at compile time.

**Which file is the standard module.** `siyoc` resolves `import "std/io"`
beside the importing file first (`std/io.siyo` there), then in "dev mode" at
`$CWD/src/main/resources/std/io.siyo`, then on the classpath. Only
SiyoLLVM's own module gets intrinsics: the classpath resource, or the dev-mode
file when its bytes are exactly the shipped resource's (as when SiyoLLVM runs
in its own source tree). A program's own `std/io.siyo` beside it, or a
different dev-mode file, is compiled as ordinary Siyo code, as `siyoc` would
compile it (calls to it are never intrinsics). Note that the dev-mode lookup
means running SiyoLLVM from a directory holding another project's
`src/main/resources/std/` uses that project's files.

**std/io** follows the reference's `java.io` calls:

- Paths are `java.io.File`'s: repeated `/` collapsed and a trailing `/`
  dropped, relative to the working directory. A path holding NUL raises
  `java.io.FileNotFoundException: Invalid file path` when opened and is
  `false`/`[]` for the queries; a null path raises `NullPointerException`.
- `readFile`/`readLines` decode UTF-8 as `FileReader` does, each malformed
  sequence becoming U+FFFD by Java's rules (a UTF-8-encoded surrogate is one
  U+FFFD, a truncated sequence at the end is one); lines end at `\n`, `\r` or
  `\r\n`, as `BufferedReader.readLine` splits them; `readFile` joins the
  lines with `\n` (so a final line terminator, and a CR, is not kept), and an
  empty file is `""` / `[]`.
- `writeFile` creates or truncates, `appendFile` creates or appends; text is
  written as UTF-8 with each lone surrogate as `?` (`FileWriter`). A null
  content raises `NullPointerException` after the file is opened.
- A failed open raises `java.io.FileNotFoundException` with Java's message,
  `<path> (<strerror text>)` (the normalised path as the program wrote it;
  `sub (Is a directory)`, `missing.txt (No such file or directory)`,
  `/proc/version (Permission denied)`); a catch variable receives the message.
  A read or write failing after the open raises `java.io.IOException`.
- `exists`, `isFile`, `isDir` follow symbolic links; `mkdir` is `mkdirs`
  (parents too, result ignored); `delete` removes a file or an empty directory
  and returns whether it did; `eprintln` writes a line to stderr (a lone
  surrogate as `?`).
- **`listDir` order:** the reference returns `File.list()` order, the file
  system's directory order, which is unspecified and differs between
  directories and machines. SiyoLLVM sorts the names by their bytes. Entries
  `.`/`..` are omitted; a missing path, a file or an unreadable directory
  gives `[]`.

**std/math** has the reference's signatures, which are int-only for `abs`,
`min` and `max` (`math.abs(-2.5)` and `math.abs(-3L)` are bind errors there
and here) and float-only for the rest (`math.sqrt(2)` is a bind error: module
functions do not widen arguments):

- `sqrt(n: float) -> float` is IEEE square root, correctly rounded like
  `StrictMath.sqrt` (`sqrt(-1.0)` is `NaN`, `sqrt(-0.0)` is `-0.0`).
- `floor(n: float) -> int` and `ceil(n: float) -> int` are the reference's
  `toInt(StrictMath.floor(n))`: the int, with `NaN` giving 0 and values
  beyond the int range (±`Infinity` too) saturating.
- `abs(n: int)`, `min(a: int, b: int)`, `max(a: int, b: int)` return int;
  `abs(-2147483648)` is `-2147483648`, as `Math.abs`.
- `pow` is **rejected** (`[llvm] std/math.pow() is not supported by
  SiyoLLVM`): the reference's `StrictMath.pow` is fdlibm's algorithm, whose
  results the C library's `pow` does not reproduce bit for bit, and SiyoLLVM
  does not give a different answer to the same program. The reference's
  `std/math` has no other members (`math.PI` is a bind error there and here).

None of these, nor float `%`, calls libm, which SiyoLLVM does not link.

**std/os:** `args()` is the program's arguments (after the executable),
`env(name)` the variable or `""` when unset (`NullPointerException` for a null
name), `cwd()` the working directory, `exit(code)` flushes stdout and stderr
and ends the process with `code & 0xFF`, inside `try` too (it is not an
exception).

**Encodings.** File names, arguments, the environment and the working
directory cross to the operating system as the JVM's `sun.jnu.encoding` does:
UTF-8 when the locale's codeset is UTF-8, otherwise US-ASCII as in the C and
POSIX locales, where each non-ASCII character of a name is written as one
`?`, a supplementary character such as an emoji too (`writeFile("ç.txt", …)`
creates `?.txt` and `writeFile("😀x.txt", …)` creates `?x.txt`, under
`LC_ALL=C` as on the JVM) and
each non-ASCII byte read (an argument, a listed name) becomes U+FFFD. File
contents are always UTF-8.

## Deviations from `siyoc run`

| Situation | `siyoc run` (0.9.0) | SiyoLLVM |
|---|---|---|
| Uncaught exception (`throw`, `error()`, any runtime error) | exception line plus a Java stack trace | exception line only; same exit status (1) |
| `StackOverflowError` inside `try` | caught; the catch variable is `"StackOverflowError"` | not catchable: the program stops as for an uncaught one |
| Recursion depth at which stack overflow is reported | depends on the JVM thread stack (about 10 000–100 000 frames) | fixed 16 MiB program stack; usually deeper |
| stdout closed early (e.g. piped into `head`) | keeps running, exit 0 | killed by SIGPIPE (exit 141 from the shell), as C programs are |
| A `bool`/`long`/`string` function falling off its end without `return` | `VerifyError` at class load (`int` functions return 0) | returns the type's default (`false`, `0L`, null) |
| `fn main() -> int` | crashes with `NoSuchMethodError` | rejected at compile time |
| A null array (from an `any`, or a global read before its initialiser) indexed, assigned into or passed to `len`/`push`/`pop`/`removeAt` | `java.lang.NullPointerException: Cannot invoke "java.util.List.get(int)" because "<local0>" is null` (a helpful message naming JVM internals) | `java.lang.NullPointerException`; a catch variable receives `NullPointerException` |
| A null map used as a receiver (`m[k]`, `m[k] = v`, `m.get(k)` and the other methods, `for k in m`) | `java.lang.NullPointerException: Cannot invoke "codeanalysis.SiyoMap.get(Object)" because "<local0>" is null` (the method and overload called; a helpful message naming JVM internals) | `java.lang.NullPointerException`; a catch variable receives `NullPointerException`. When the null map came from a map read (e.g. `mm["q"]["zz"]`) the JVM message is deterministic (`Cannot invoke "codeanalysis.SiyoMap.get(Object)" because the return value of "codeanalysis.SiyoMap.get(Object)" is null`) while SiyoLLVM prints a bare `java.lang.NullPointerException` |
| A null struct (from a variable or field holding null) whose field is read or written | `java.lang.NullPointerException: Cannot invoke "java.util.Map.get(Object)" because "<local3>" is null` (`Map.put(Object, Object)` for a write; a helpful message naming JVM internals) | `java.lang.NullPointerException`; a catch variable receives `NullPointerException` |
| Null `any` or array element (other than the literal `null`) read into an `int` or `bool` | `java.lang.NullPointerException: Cannot invoke "java.lang.Integer.intValue()" because the return value of "<Class>.f(Object)" is null` (the helpful message names where the null came from: a call, `"<local1>"`, a field, `"java.util.List.get(int)"` for an element, `"java.util.List.set(int, Object)"` for the element an assignment replaced) | `java.lang.NullPointerException: Cannot invoke "java.lang.Integer.intValue()"` (`Boolean.booleanValue()` for bool), without the `because …` part; a catch variable receives that shorter message |
| String builtin or ordering on a null string | `java.lang.NullPointerException: Cannot invoke "String.length()" because "<Class>.<global>" is null` (a helpful message naming JVM internals) | `java.lang.NullPointerException`; a catch variable receives `NullPointerException` instead of the helpful message |
| `toUpper` of characters whose Java upper case is several characters, other than `ß` | one-to-many mapping from Unicode SpecialCasing | the character is kept, or mapped to a single character (see below) |
| `io.listDir` order | `File.list()`: the file system's directory order | sorted by the names' bytes |
| File names, arguments and environment under a locale whose codeset is neither UTF-8 nor ASCII (e.g. ISO-8859-1) | encoded with that charset | treated as US-ASCII |
| `strerror` text in I/O exception messages | the JVM's (localised by the locale's `LC_MESSAGES`) | the C library's in the C locale (English) |
| `io.mkdir` of a path through `..` | `File.mkdirs` makes the canonical path's parents | makes the parents along the path as written |
| `toLower` of `Σ` ending a word | final `ς` | `σ` |
| A null `any` (other than the literal `null`) or null array element read as a `float` | `java.lang.NullPointerException: Cannot invoke "java.lang.Number.doubleValue()" because "<local0>" is null` (the helpful message names where the null came from: `"<local0>"`, `the return value of "java.util.List.get(int)"` for an element, …) | `java.lang.NullPointerException: Cannot invoke "java.lang.Number.doubleValue()"`, without the `because …` part (a missing map value or unset struct field gives the reference's full message) |
| `math.pow` | `StrictMath.pow` (fdlibm) | rejected at compile time |
| `toUpper`/`toLower` of characters added after Unicode 15.0 | unchanged (Java 21 knows Unicode 15.0) | mapped by glibc's newer tables (glibc 2.43 measured) |

**Case mapping, measured.** Every code point was mapped singly by Java 21
(`String.toUpperCase()`/`toLowerCase()`, default locale `en_US` under
`LC_ALL=C`) and by the runtime's rule with glibc 2.43. They differ only here:

- Java's one-to-many upper case, which SiyoLLVM does not produce: U+0149 `ŉ`,
  U+01F0 `ǰ`, U+0390 `ΐ`, U+03B0 `ΰ`, U+0587 `և`, U+1E96–U+1E9A,
  U+1F50, U+1F52, U+1F54, U+1F56, U+1F80–U+1FAF (Greek with ypogegrammeni;
  glibc maps the lower-case ones to their single title-case letter
  U+1F88–U+1FAF), U+1FB2–U+1FB4, U+1FB6, U+1FB7, U+1FBC, U+1FC2–U+1FC4,
  U+1FC6, U+1FC7, U+1FCC, U+1FD2, U+1FD3, U+1FD6, U+1FD7, U+1FE2–U+1FE4,
  U+1FE6, U+1FE7, U+1FF2–U+1FF4, U+1FF6, U+1FF7, U+1FFC, the ligatures
  U+FB00–U+FB06 and U+FB13–U+FB17. (U+1FB3/U+1FC3/U+1FF3 upper-case to
  U+1FBC/U+1FCC/U+1FFC.)
- Pairs only glibc knows (Unicode 16 and later): U+019B/U+A7DC,
  U+0264/U+A7CB, U+1C89/U+1C8A, U+A7CC–U+A7CF, U+A7D2–U+A7D5, U+A7DA/U+A7DB,
  U+10D50–U+10D65/U+10D70–U+10D85, U+16EA0–U+16EB8/U+16EBB–U+16ED3. Another
  glibc version may differ here.

The context-dependent final sigma cannot show up in a per-character
comparison and is listed separately above. `case_mapping` in the corpus uses
none of these characters.

## Platform

Linux with glibc, tested on x86_64 only (aarch64 is intended but untested). The IR declares only functions of the
SiyoLLVM C runtime (`siyo_rt_*`), which clang compiles from C11 source shipped
in the jar and links with the program, and the LLVM intrinsics `llvm.sqrt.f64`
and `llvm.fptosi.sat.i32.f64`, which clang lowers to instructions (no library
call; tested at `-O0`, `-O1` and `-O2`). The runtime uses libc (including
pthreads) only; libm is not linked. The IR leaves the target triple to clang. clang 15 or newer is required
(opaque pointers) but only clang 19 is tested (CI ubuntu-24.04 and local 19.1.7); clang 15–18 are intended
but untested.
