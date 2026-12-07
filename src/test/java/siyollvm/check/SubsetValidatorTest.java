package siyollvm.check;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import siyollvm.frontend.Frontend;
import siyollvm.frontend.FrontendResult;
import siyollvm.frontend.SourceDiagnostic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubsetValidatorTest {

    static List<SourceDiagnostic> validate(String source) {
        FrontendResult result = Frontend.analyze("v.siyo", source);
        assertTrue(result.diagnostics().isEmpty(), "frontend rejected test program: " + result.diagnostics());
        return SubsetValidator.validate(result.program());
    }

    /** Declarations SiyoLLVM cannot compile are rejected by the frontend's syntax scan, the rest here. */
    static void assertRejected(String source, String construct) {
        FrontendResult result = Frontend.analyze("v.siyo", source);
        List<SourceDiagnostic> diagnostics = result.program() == null
                ? result.diagnostics() : SubsetValidator.validate(result.program());
        assertTrue(diagnostics.stream().anyMatch(d ->
                        d.message().equals("[llvm] " + construct + " not supported by SiyoLLVM")),
                "expected '" + construct + "' in " + diagnostics);
    }

    @Test
    void supportedProgramHasNoDiagnostics() {
        String source = """
                mut counter = 0
                mut greeting = "hi\\0there"
                fn add(a: int, b: int) -> int { return a + b }
                fn wide(a: long, b: int) -> long { return a * b + b - 1L }
                fn check(flag: bool, s: string) -> bool { return !flag || s == "x" && s != greeting }
                fn main() {
                  mut i = 0
                  while i < 10 { i += 1 if i % 2 == 0 { continue } if i > 7 { break } }
                  for mut j = 0 j < 3 j = j + 1 { print(j) }
                  do { i = i - 1 } while i > 0
                  println(add(1, 2) << 3 >> 1 & 7 | 8 ^ ~1)
                  println(wide(5L, 2) / 2L % 3L)
                  println(-i + +i)
                  println(check(true, "x"))
                  println(1L == 1)
                  println(greeting)
                  counter = counter + 1
                }
                """;
        assertEquals(List.of(), validate(source));
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            fn main() { mut m = #{1} println(m) }                           | sets are
            fn main() { mut f = fn(x: int) -> int { x } println(f(1)) }     | lambdas are
            fn main() { println(len(5)) }                                   | len() on int is
            fn main() { println(len(true)) }                                | len() on bool is
            fn main() { println(typeOf(2.5)) }                              | the builtin typeOf() is
            fn main() -> int { return 1 }                                    | entry points returning a value are
            fn init() -> int { return 1 } fn main() { }                      | entry points returning a value are
            """)
    void unsupportedConstructIsRejected(String source, String construct) {
        assertRejected(source, construct);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            fn main() { println("a" + 1) }
            fn main() { println(1 + "a") }
            fn main() { println("a" + true) }
            fn main() { println(false + "a") }
            fn main() { println("a" + 5L + "b") }
            fn main() { mut s = "a" println(s + s) }
            fn main() { mut y = 3 println("x$y") }
            fn main() { mut y = 3L println("x${y + 1} \\$y") }
            fn main() { mut s = "a" s += "z" s += 1 println(s) }
            fn main() { println(toString(1) + toString(2L) + toString(true) + toString("s")) }
            """)
    void stringConcatenationIsSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            fn main() { println(len("abc")) }
            fn main() { mut s = "abc" println(substring(s, 1, len(s))) }
            fn main() { println(contains("abc", "b")) }
            fn main() { println(indexOf("abc", "c")) }
            fn main() { println(startsWith("abc", "a") && endsWith("abc", "c")) }
            fn main() { println(replace("abc", "b", "x")) }
            fn main() { println(trim(" a ")) }
            fn main() { println(toUpper("a") + toLower("B")) }
            fn main() { println(chr(65) + ord("A")) }
            fn main() { println(parseInt("1") + parseLong("2")) }
            fn main() { println(toLong(1) + toInt(2L) + toInt("3")) }
            fn main() { println("a" < "b") }
            fn main() { mut a = "a" println(a <= "b" && a > "c" && a >= "d") }
            fn f(s: string) -> int { return len(trim(s)) } fn main() { println(f(" x ")) }
            """)
    void stringBuiltinsAndOrderingAreSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    @Test
    void unsupportedArgumentOfAStringBuiltinIsRejected() {
        assertRejected("fn main() { println(contains(\"a\", toString(#{1}))) }", "sets are");
    }

    // float is Java's double: literals, arithmetic and comparison (an int or
    // long operand widens), unary minus, the binder's widenings, any values
    // (boxed Double, unboxed through Number), parseFloat, and every container.
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            fn main() { mut d = 1.5 println(d) }
            fn main() { println("a" + 1.5) }
            fn main() { println("d=${1.5}") }
            fn main() { println(toString(1.5)) }
            fn main() { mut a = [1.5, 2.5] println(a) }
            fn main() { mut d = 1.5 d += 1 d *= 2L println(-d + +d) }
            fn main() { println(1 + 2.5 - 7L / 2.0 % 3.5 * 2) }
            fn main() { imut n = 0.0 / 0.0 println(n == n) println(n != n && n < 1 && n <= 1L && n > 1.0 && n >= 2) }
            fn main() { mut f: float = 3 mut g: float = 3L println(f + g) }
            fn half(x: float) -> float { return x / 2 } fn three() -> float { return 3 } fn main() { println(half(5) + three()) }
            fn main() { mut a: any = 1.5 imut f: float = a println(a + 1.0) println(1.0 < a) println(a == f) }
            fn main() { println(parseFloat("1.5") + parseFloat(" 2e3 ")) }
            fn main() { mut a: any = "1.5" println(parseFloat(a)) }
            fn main() { imut x = try { 1.5 } catch e { 2.5 } println(x) }
            fn main() { mut m: Map<string, float> = {"a": 1} m["b"] = 2 m["a"] += 0.5 println(m) }
            fn main() { mut xs: float[] = [] push(xs, 1) println(pop(xs) + xs[0] + len(xs)) }
            mut g: float = 1 fn main() { g += 0.5 println(g) }
            fn main() { println(toInt(2.5) + toInt(0.0 / 0.0) + toInt(5) + toInt(5L) + toInt("5")) }
            fn main() { println(toFloat(3) + toDouble(-4)) }
            fn f(x: float) -> int { return toInt(x) } fn main() { println(f(toFloat(1))) }
            `import "std/math" fn main() { println(math.sqrt(2.0) + math.floor(-2.5) + math.ceil(2.5)) }`
            `import "std/math" fn main() { println(math.abs(-3) + math.min(1, 2) + math.max(1, 2)) }`
            `import "std/math" as m fn f(a: any) -> float { return m.sqrt(a) } fn main() { println(f(4)) }`
            struct S { xs: float[] } fn main() { imut s = S { xs: [] } push(s.xs, 1.5) }
            struct S { xs: float[] } fn main() { mut s: S = S { xs: [] } push(s.xs, 1.5) }
            struct S { xs: any[] } fn f(s: S) { push(s.xs, 1.5) } fn main() { }
            struct S { xs: float[] } struct O { s: S } fn main() { imut o = O { s: S { xs: [] } } push(o.s.xs, 1.5) }
            struct S { xs: float[] } fn main() { imut ss: S[] = [S { xs: [] }] push(ss[0].xs, 1.5) }
            fn f() -> float[] { return [] } fn main() { push(f(), 1.5) }
            fn main() { imut m: Map<string, float[]> = {"k": []} push(m["k"], 1.5) }
            fn main() { imut xs: Array<any[]> = [[]] push(xs[0], 1.5) push(pop(xs), 2.5) }
            """)
    void floatsAreSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    // The reference runs push(int[], 1.5), leaving a Double in an int array,
    // so a push of a float needs an element type declared float or any; a
    // struct in an inferred mut local or an inferred array of structs is not
    // followed (see docs/SUBSET.md for the workarounds). Assigning or returning a float as an any fails its verifier.
    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            fn main() { mut xs: int[] = [1] push(xs, 1.5) }                      | push() of a float onto an array not known to hold floats or any values is
            fn main() { mut xs = ["a"] push(xs, 1.5) }                           | push() of a float onto an array not known to hold floats or any values is
            fn f(xs: int[]) { push(xs, 1.5) } fn main() { }                      | push() of a float onto an array not known to hold floats or any values is
            struct S { xs: int[] } fn main() { imut s = S { xs: [1] } push(s.xs, 1.5) }  | push() of a float onto an array not known to hold floats or any values is
            struct S { xs: float[] } fn main() { mut s = S { xs: [] } push(s.xs, 1.5) }  | push() of a float onto an array not known to hold floats or any values is
            struct S { xs: float[] } fn main() { imut rs = [S { xs: [] }] push(rs[0].xs, 1.5) } | push() of a float onto an array not known to hold floats or any values is
            fn f() -> int[] { return [1] } fn main() { push(f(), 1.5) }          | push() of a float onto an array not known to hold floats or any values is
            fn main() { imut xs: Array<int[]> = [[1]] push(xs[0], 1.5) }         | push() of a float onto an array not known to hold floats or any values is
            fn main() { mut a: any = "s" a = 1.5 println(a) }                    | assignments of float to any are
            fn f() -> any { return 1.5 } fn main() { println(f()) }              | returning float from a function returning any is
            """)
    void unsupportedFloatConstructsAreRejected(String source, String construct) {
        assertRejected(source, construct);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            fn main() { try { println(1) } catch e { println(e) } }
            fn main() { try { throw "s" } catch e: string { println(e) } }
            fn main() { try { throw 1 } catch e: int { println(e + 1) } }
            fn main() { try { throw 2L } catch e: long { println(e) } }
            fn main() { try { throw true } catch e: bool { println(!e) } }
            fn main() { try { throw 1.5 } catch e: float { println(e) } }
            fn main() { throw [1.5] }
            fn main() { try { println(1) } catch e: float { println(1) } }
            fn main() { imut x = try { 1 } catch e: float { 2 } println(x) }
            fn main() { try { throw null } catch e: any { println(e) } }
            fn main() { mut a: any = 3 throw a }
            fn main() { error("E1") }
            fn main() { try { error("E1") } catch e { try { throw e + "2" } catch f { println(f) } } }
            fn main() { for mut i = 0 i < 3 i = i + 1 { try { if i == 1 { continue } if i == 2 { break } } catch e { continue } } }
            fn f() -> int { try { return 1 } catch e { return 2 } } fn main() { println(f()) }
            fn f() -> int { try { 1 } catch e { 2 } } fn main() { println(f()) }
            fn f() -> int { error("x") } fn main() { println(f()) }
            fn main() { try { mut i = 0 while i < 3 { i += 1 if i == 2 { throw i } } } catch e { println(e) } }
            """)
    void exceptionsAreSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            fn main() { try { mut a = #{1} } catch e { println(e) } }              | sets are
            fn main() { try { println(1) } catch e { mut a = #{1} } }              | sets are
            fn main() { try { try { println(1) } catch e { mut d = #{1} } } catch e { } } | sets are
            fn main() { throw #{1} }                                               | sets are
            fn main() { throw [#{1}] }                                             | sets are
            fn main() { error(toString(#{1})) }                                    | sets are
            fn main() { try { println(1) } catch e: fn(int) -> int { println(1) } } | catch variables of type closure are
            fn main() { imut x = try { 1 } catch e: fn(int) -> int { 2 } println(x) } | catch variables of type closure are
            """)
    void unsupportedExceptionConstructsAreRejected(String source, String construct) {
        assertRejected(source, construct);
    }

    // A try expression is accepted where the reference evaluates it on an
    // empty operand stack; elsewhere its exception handler mostly fails
    // verification (VerifyError).
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            fn main() { imut x = try { parseLong("z") } catch e { 0L - 1L } println(x) }
            fn main() { imut x = try { 1 } catch e { 2 } println(x) }
            fn main() { imut s = try { "a" } catch e { "b" + e } println(s) }
            fn main() { mut x = 0L x = try { parseLong("1") } catch e { 2L } println(x) }
            fn main() { try { parseLong("z") } catch e { println(e) } }
            fn main() { if try { 1 / 0 == 0 } catch e { false } { println(1) } }
            fn main() { throw try { "a" } catch e { "b" } }
            fn f() -> int { return try { 1 / 0 } catch e { 0 } } fn main() { println(f()) }
            fn f(x: long, s: string) -> long { return x } fn main() { imut v = f(try { 1L } catch e { 2L }, "s") println(v) }
            fn main() { imut s = toString(try { 1 } catch e { 2 }) println(s) }
            fn main() { imut l: long = try { 1 } catch e { 2 } println(l) }
            fn main() { imut v = try { try { 1 } catch e { 2 } } catch e { 3 } println(v) }
            fn main() { imut v = try { throw 1 } catch e: int { e } println(v) }
            fn main() { imut v = try { error("x") } catch e { e } println(v) }
            fn main() { imut v: string = try { mut z = 1 } catch e { "c" } println(v) }
            fn main() { imut v = try { parseLong("z") } catch e { "s" } println(v) }
            mut g = try { mut t = "a" t + "b" } catch e { "c" }
            """)
    void tryExpressionsAreSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    private static final String TRY_POSITION = "try expressions here (only as a statement, a declaration's or"
            + " assignment's value, a condition, a returned or thrown value, or the first argument of a"
            + " function or toString) are";

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            fn main() { println(try { 1 } catch e { 2 }) }
            fn main() { imut x = 1L + try { 1L } catch e { 2L } println(x) }
            fn main() { imut s = "a" + try { "b" } catch e { "c" } println(s) }
            fn f(a: int, b: long) -> long { return b } fn main() { imut x = f(1, try { 1L } catch e { 2L }) println(x) }
            fn f(x: long) -> long { return x } fn main() { println(f(try { 1L } catch e { 2L })) }
            fn main() { mut x = 1L x += try { 1L } catch e { 2L } println(x) }
            fn f() -> long { return 1L } fn g(a: long, b: long) -> long { return a } fn main() { imut x = g(f(), try { 1L } catch e { 2L }) println(x) }
            fn main() { imut x = try { 1L } catch e { 2L } + 1L println(x) }
            fn main() { imut s = substring(try { "abc" } catch e { "" }, 0, 1) println(s) }
            fn main() { error(try { "a" } catch e { "b" }) }
            """)
    // The reference fails verification on all but the last three (the left
    // operand, a string builtin's and error()'s argument), which are not
    // established positions and are rejected too.
    void tryExpressionsOutsideTheEmptyStackPositionsAreRejected(String source) {
        assertRejected(source, TRY_POSITION);
    }

    @Test
    void tryExpressionBodyEndingInAVoidCallIsRejected() {
        // The reference has no value to push and fails to compile the method.
        assertRejected("fn main() { imut s: string = try { println(1) } catch e { \"c\" } println(s) }",
                "try expression bodies ending in a call with no value are");
        assertRejected("fn main() { imut s = try { \"a\" } catch e { println(e) } println(s) }",
                "try expression bodies ending in a call with no value are");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            fn main() { mut a: any = 1 println(a) }
            fn main() { mut a: any = 2L print(a) }
            fn main() { mut a: any = true println(toString(a)) }
            fn main() { mut a: any = "s" a = "t" println(a + "!") }
            fn main() { mut a: any = null a = null println("x" + a) }
            fn f(x: any) -> any { return x } fn main() { println(f(1)) }
            fn f(x: any) -> int { return x } fn main() { println(f(1) + 1) }
            fn f(x: any) -> any { return x } fn main() { imut n: int = f(1) imut l: long = f(2L) imut b: bool = f(true) imut s: string = f("s") println(s) }
            fn g(n: int, s: string) -> int { return n } fn f(x: any) -> any { return x } fn main() { println(g(f(1), f("s"))) }
            fn f(x: any) -> any { return x } fn main() { mut n = 0 n = f(3) println(n) }
            fn main() { mut a: any = 1 println(a == 1) println(a != "s") println(5L == a) println(a == true) }
            fn main() { mut a: any = 1 mut b: any = 2 println(a == b) println(a != null) }
            fn f(x: string) -> bool { return x == null } fn main() { println(f("a")) }
            fn main() { imut s: string = null println(s) println(null) }
            fn f(x: any) -> any { return x } fn main() { println(f(null) == null) }
            fn main() { mut x: any = 1.5 println(x) }
            """)
    void anyValuesAreSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    @Test
    void anyGlobalIsSupported() {
        assertEquals(List.of(), validate("mut g: any = 5\nmut h: any = \"s\"\nfn main() { println(g) h = null println(h) }"));
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            fn main() { mut a: any = "s" println(a < "b") }                    | operator LessThan on any and string is
            fn main() { mut a: any = "s" println("a" >= a) }                   | operator GreaterOrEqualsThen on string and any is
            fn main() { mut a: any = 1 a += 1 println(a) }                     | assignments of int to any are
            fn main() { mut a: any = 1 println(a & 1) }                        | operator BitwiseAnd on any and int is
            fn main() { mut a: any = 1 println(2 << a) }                       | operator LeftShift on int and any is
            fn main() { mut a: any = true println(a && true) }                 | operator LogicalAnd on any and bool is
            fn main() { mut a: any = true println(!a) }                        | unary operator LogicalNegation on any is
            fn main() { mut a: any = true if a { println(1) } }                | conditions of type any are
            fn main() { mut a: any = true while a { println(1) } }             | conditions of type any are
            fn main() { mut a: any = 1 println(toLong(a)) }                    | arguments of type any to toLong() are
            fn main() { mut a: any = "1" println(parseLong(a)) }               | arguments of type any to parseLong() are
            fn main() { mut a: any = "1" println(toInt(a)) }                   | arguments of type any to toInt() are
            fn main() { mut a: any = 1.5 println(toInt(a)) }                   | arguments of type any to toInt() are
            fn main() { mut a: any = 1 println(toFloat(a)) }                   | arguments of type any to toFloat() are
            fn main() { mut a: any = 1 println(toDouble(a)) }                  | arguments of type any to toDouble() are
            fn main() { mut a: any = 1 println(substring("ab", a, 2)) }        | arguments of type any to substring() are
            fn main() { mut a: any = 65 println(chr(a)) }                      | arguments of type any to chr() are
            fn main() { mut a: any = 1 a = 2 println(a) }                      | assignments of int to any are
            fn main() { mut a: any = 1 a = true println(a) }                   | assignments of bool to any are
            fn f() -> any { return 7 } fn main() { println(f()) }              | returning int from a function returning any is
            fn f() -> any { return 7L } fn main() { println(f()) }             | returning long from a function returning any is
            """)
    void unsupportedUsesOfAnyAreRejected(String source, String construct) {
        assertRejected(source, construct);
    }

    // The checks the JVM backend makes where an any is used (checkcast,
    // unboxing, SiyoRuntime.lengthOf and iterable), as the reference runs them.
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            fn main() { mut a: any = 1 println(a + 1) println(2 - a) println(a * 3) println(4 / a) println(a % 2) }
            fn main() { mut a: any = 1 println(a < 2) println(2 <= a) println(a > 0) println(a >= 1) }
            fn main() { mut a: any = 1L println(a + 1L) println(2L * a) println(a < 3L) mut n = 1L n += a println(n) }
            fn main() { mut a: any = 1 mut n = 0 n += a n -= a println(n) imut b: any = a + 1 println(b) }
            fn main() { mut a: any = "s" println(len(a)) println(trim(a)) println(contains("abc", a)) println(parseInt(a)) }
            fn main() { mut a: any = "s" println(substring(a, 0, 1) + replace(a, "s", "t") + toLower(a)) println(ord(a)) }
            fn main() { imut a: any = [1] for x in a { println(x) } imut m: any = {"k": 1} for k in m { println(k) } }
            fn main() { for c in "ab" { println(len(c)) println(ord(c)) } }
            fn main() { imut n = {"a": 1} println(n["a"] + 1) }
            struct P { x: int } fn f(a: any) { imut p: P = a p.x += 1 println(p.x * 2) } fn main() { f(P { x: 1 }) }
            fn f(a: any) -> int { return len(a) } fn main() { println(f(null)) }
            """)
    void checkedUsesOfAnyAreSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    /** Uses of an any the reference rejects when binding (any op any, a["k"]) never reach the validator. */
    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            struct P { x: int, y: int } fn f(a: any) { imut p: P = a println(p.x * p.y) } fn main() { f(P { x: 1, y: 2 }) } | Binary operator '*' is not defined
            fn main() { imut a: any = {"k": 1} println(a["k"]) }                                                               | Cannot convert type
            """)
    void erasedUsesTheReferenceCannotBindAreBindErrors(String source, String message) {
        FrontendResult result = Frontend.analyze("p.siyo", source);
        assertEquals(null, result.program());
        assertTrue(result.diagnostics().get(0).message().contains(message), result.diagnostics().toString());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            fn main() { mut a = [1, 2] println(a) }
            fn main() { mut xs: int[] = [] push(xs, 1) xs.push(2) println(len(xs)) }
            fn main() { mut ys: Array<string> = [] ys.push("a") println(ys[0]) }
            fn main() { mut xs = [1L] xs[0] = 2 xs[0] += 3L println(xs) }
            fn main() { mut xs = [true] println(xs[0] = false) }
            fn main() { mut xs = [1] println(pop(xs)) removeAt(xs, 0) xs.removeAt(0) println(xs.pop()) }
            fn main() { mut n = [[1], [2]] println(n[0][0]) n[1].push(3) n[0][0] = 4 }
            fn main() { mut a: any[] = [] push(a, 1) push(a, null) imut x: int = a[0] println(x) }
            fn f(xs: int[]) -> int[] { return xs } fn main() { println(f([1])) }
            fn f(xs: any) -> any { return xs } fn main() { imut xs: int[] = f([1]) println(xs) }
            fn main() { imut a: any = [1] imut xs: int[] = a println(a == xs) println("v=" + a) }
            fn main() { imut a: any = [[1]] println(a[0]) }
            fn main() { mut a: any = 1 a = [2] println(a) }
            fn main() { mut xs = ["a"] println("${xs}" + toString(xs)) print(xs) }
            fn main() { try { throw [1] } catch e: int[] { println(e) } }
            fn main() { imut x = try { [1] } catch e { [2] } println(x) }
            fn main() { mut xs = [[1]] push(xs, xs) println(len(xs)) }
            mut g = [1, 2]
            """)
    void arraysAreSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            fn main() { mut xs = [3, 1] sort(xs, fn(a: int, b: int) -> int { return a - b }) }        | the builtin sort() is
            fn main() { mut xs = [3, 1] println(map(xs, fn(a: int) -> int { return a })) }           | the builtin map() is
            fn main() { mut xs = [3, 1] println(filter(xs, fn(a: int) -> bool { return a > 1 })) }   | the builtin filter() is
            fn main() { mut xs = [3, 1] println(reduce(xs, fn(a: int, b: int) -> int { return a + b }, 0)) } | the builtin reduce() is
            fn main() { mut xs = [3, 1] forEach(xs, fn(a: int) { println(a) }) }                     | the builtin forEach() is
            fn main() { mut xs = [1] println(xs[0] + len(xs[0])) }                                  | len() on int is
            fn main() { mut xs: int[] = [1] push(xs, 1.5) }                                         | push() of a float onto an array not known to hold floats or any values is
            """)
    void unsupportedArrayConstructsAreRejected(String source, String construct) {
        assertRejected(source, construct);
    }

    // for … in is the binder's desugaring: a block declaring _colN and a for
    // loop over _idxN < len(_colN) whose body reads _colN[_idxN]. Over an
    // array, range(), split() or a string it is only len and indexing.
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            fn main() { for x in [1, 2, 3] { if x == 2 { continue } if x == 3 { break } println(x) } }
            fn main() { mut xs = [1] for x in xs { if x < 3 { push(xs, x + 1) } } println(xs) }
            fn main() { for row in [[1], [2, 3]] { for x in row { println(x) } } }
            fn main() { mut a: any[] = [] push(a, "s") for x in a { println(x) } }
            fn main() { for s in ["a", "b"] { println(s + "!") } }
            fn main() { mut t = 0 for i in range(0, 10) { t = t + i } println(t) }
            fn main() { println(range(3, 0)) imut r: int[] = range(-1, 1) println(len(r)) }
            fn main() { imut parts = split("a,b,,", ",") println(len(parts)) println(parts[0] + "!") }
            fn main() { for p in split("a b", " ") { println(len(p)) } }
            fn main() { imut s = "abc" println(s[0]) println(s[len(s) - 1] + "!") }
            fn main() { for c in "héy" { println(c) } }
            fn main() { for c in "ab" { imut s: string = c println(len(s) + ord(s)) } }
            fn f(s: string, i: int) -> string { return s[i] } fn main() { println(f("ab", 1)) }
            mut g = split("x,y", ",")
            mut h = range(0, 2)
            """)
    void forInRangeSplitAndStringIndexingAreSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            fn main() { imut s = set() for v in s { println(v) } }                    | for … in over sets is
            fn main() { imut ch = channel() for m in ch { println(m) } }              | the builtin channel() is
            """)
    void forInOverOtherCollectionsIsRejected(String source, String construct) {
        assertRejected(source, construct);
    }

    // The reference writes through an erased receiver with invokeinterface,
    // which raises IncompatibleClassChangeError for a non-list; SiyoLLVM does
    // not reproduce that error, so only reads (a checkcast to List) are
    // accepted. (a[0].push(2) on an any element binds as a Java method call.)
    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            fn main() { imut a: any[] = [] push(a, [1]) a[0][0] = 2 }       | index assignment on any values is
            fn main() { imut a: any[] = [] push(a, [1]) push(a[0], 2) }     | push() on any values is
            fn main() { imut a: any[] = [] push(a, [1]) println(pop(a[0])) } | pop() on any values is
            fn main() { imut a: any[] = [] push(a, [1]) removeAt(a[0], 0) } | removeAt() on any values is
            """)
    void writesThroughAnErasedReceiverAreRejected(String source, String construct) {
        assertRejected(source, construct);
    }

    // Structs: literals, field reads and writes (compound ones too), struct
    // values as variables, parameters, returns, elements, fields and any values.
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            struct P { x: int } fn main() { println(1) }
            struct P { x: int, s: string } fn main() { imut p = P { s: "a", x: 1 } println(p) println(p.x + 1) }
            struct P { x: int } fn main() { mut p = P { x: 1 } p.x = 2 p.x += 3 println(p.x) }
            struct P { x: int } fn f(p: P) -> P { p.x = 9 return p } fn main() { println(f(P { x: 1 }).x) }
            struct P { x: int } struct B { p: P, xs: int[] } fn main() { imut b = B { p: P { x: 1 }, xs: [1] } b.p.x = 99 println(b.xs[0] + b.p.x) }
            struct P { x: int } fn main() { imut ps = [P { x: 1 }] ps[0].x = 2 println(ps) }
            struct P { x: int } fn main() { imut a: any = P { x: 1 } imut p: P = a println(a == p) println("$p" + toString(p)) }
            struct P { l: long, b: bool, a: any } fn main() { imut p = P { l: 1, b: true, a: null } println(p.l + 1L) println(!p.b) }
            struct P { x: int } fn main() { println(typeName(P { x: 1 })) println(typeName(1)) }
            struct P { x: int } fn main() { try { throw P { x: 1 } } catch e: P { println(e.x) } }
            struct P { x: int } mut g: P = null fn main() { println(g == null) }
            struct P { f: float } fn main() { imut p = P { f: 1.5 } println(p) }
            struct P { f: float } fn main() { imut p = P { f: 1 } p.f = 2 println(p.f) }
            """)
    void structsAreSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            struct P { x: int } fn main() { imut p = P { x: 1 } println(len(p)) }     | len() on struct is
            struct P { m: any } fn main() { imut p = P { m: null } p.m = #{1} }      | sets are
            struct P { f: fn(int) -> int } fn g(p: P) { println(p.f) } fn main() { } | struct fields of type closure are
            """)
    void unsupportedStructConstructsAreRejected(String source, String construct) {
        assertRejected(source, construct);
    }

    // impl methods are user functions taking self first; enum members are int literals.
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            struct P { x: int } impl P { fn get(self) -> int { return self.x } } fn main() { println(P { x: 1 }.get()) }
            struct P { x: int } impl P { fn new(x: int) -> P { return P { x: x } } fn twice(self) -> int { return self.get() * 2 } fn get(self) -> int { return self.x } } fn main() { println(P.new(2).twice()) }
            struct P { x: int } impl P { fn down(self, k: int) -> int { if k <= 0 { return 0 } return self.down(k - 1) } } fn main() { imut ps = [P { x: 1 }] println(ps[0].down(3)) }
            struct P { x: int } impl P { fn bad(self) { throw "no" } } fn main() { try { P { x: 1 }.bad() } catch e { println(e) } }
            enum C { A = 10, B, D = -3 } fn main() { println(C.B) imut xs = [C.A, C.D] println(xs[0] == C.A) }
            enum C { A, B } struct S { c: int } fn main() { mut c = C.A while c != C.B { c = c + 1 } println(S { c: C.B }) }
            """)
    void implMethodsAndEnumsAreSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            struct P { x: int } impl P { fn f(self, d: fn(int) -> int) { } } fn main() { println(1) } | parameters of type closure are
            struct P { x: int } impl P { fn m(self) { mut a = #{1} } } fn main() { println(1) }     | sets are
            """)
    void unsupportedCodeInImplMethodsIsRejected(String source, String construct) {
        assertRejected(source, construct);
    }

    /**
     * The validator's "member access on values of type any" guard is not
     * reachable from source: the binder already rejects member access on an
     * any (and on every other non-struct type).
     */
    @Test
    void memberAccessOnAnyIsABindError() {
        FrontendResult result = Frontend.analyze("p.siyo",
                "struct P { x: int } fn main() { imut a: any = P { x: 1 } println(a.x) }");
        assertEquals(null, result.program());
        assertTrue(result.diagnostics().get(0).message().contains("does not have members"),
                result.diagnostics().toString());
    }

    @Test
    void unsupportedCodeAfterReturnIsRejected() {
        assertRejected("fn f() -> int {\n  return 1\n  mut d = #{2}\n  return 2\n}\nfn main() { println(f()) }",
                "sets are");
    }

    @Test
    void unsupportedCodeInUncalledFunctionIsRejected() {
        assertRejected("fn never() { mut a = #{1} }\nfn main() { println(1) }", "sets are");
    }

    @Test
    void unsupportedCodeInDeadBranchIsRejected() {
        assertRejected("fn main() { if false { mut a = #{1} } println(1) }", "sets are");
    }

    @Test
    void unsupportedGlobalInitialiserIsRejected() {
        assertRejected("mut d = #{1}\nfn main() { println(1) }", "sets are");
    }

    @Test
    void unsupportedParameterTypeIsRejected() {
        assertRejected("fn f(x: fn(int) -> int) { }\nfn main() { println(1) }", "parameters of type closure are");
    }

    @Test
    void everyViolationIsReportedWithItsLine() {
        List<SourceDiagnostic> diagnostics = validate("fn main() {\n  mut a = #{2}\n  mut b = #{1}\n}");
        assertEquals(2, diagnostics.size(), diagnostics.toString());
        assertEquals(2, diagnostics.get(0).line());
        assertEquals(3, diagnostics.get(1).line());
    }

    @Test
    void parameterisedMainIsRejected() {
        assertRejected("fn main(x: int) { println(x) }", "entry points with parameters are");
    }


    // Maps: literals of every key and value type, map(), indexing, index
    // assignment (compound too), the accepted SiyoMap methods, len, for-in
    // (the binder's $mapKeys), printing and toString, maps as values of every
    // kind, and maps held in any (cast back, printed, compared).
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            fn main() { mut m: Map<string, int> = {"a": 1, "b": 2} m["a"] = 3 m["c"] += 1 println(m) println(m["a"] + 1) }
            fn main() { mut m: Map<int, string> = {5: "five"} println(m[5] + "!") mut e = map() e[true] = 1L println(e) }
            fn main() { mut m = map() m.set("k", 1) println(m.get("k")) println(m.has("k")) m.remove("k") println(m.size()) println(m.keys()) }
            fn main() { mut m = {"a": 1} println(len(m)) for k in m { println(k) } println(toString(m)) print(m) }
            fn f(m: Map<string, int>) -> Map<string, int> { return m } fn main() { println(f({"x": 1})) }
            struct P { m: Map<string, int> } fn main() { imut p = P { m: {"a": 1} } p.m["b"] = 2 println(p) }
            fn main() { imut xs = [{"a": 1}] xs[0]["b"] = 2 imut a: any = xs[0] imut m: Map<string, int> = a println(a == m) }
            fn main() { imut n: Map<string, int[]> = {"xs": [1, 2]} push(n["xs"], 3) imut k = {1L: {"in": true}} println(k) }
            fn main() { try { throw {"a": 1} } catch e { println(e) } imut m = {"a": 1} println("s" + toString(m) + "$m") }
            mut g = {"a": 1} fn main() { imut v: int = g.get("a") imut ks: any[] = g.keys() println(v + len(ks)) println(typeName(g)) }
            """)
    void mapsAreSupported(String source) {
        assertEquals(List.of(), validate(source));
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
            fn main() { mut m = {"a": 1} println(m.values()) }                  | map method values() is
            fn main() { mut m = {"a": 1} m.increment("a") }                     | map method increment() is
            fn main() { mut m = {"a": 1} println(m.getInt("a")) }               | map method getInt() is
            fn main() { mut m = {"a": 1} println(m.getStr("a")) }               | map method getStr() is
            fn main() { mut m = {"a": 1} println(m.getBool("a")) }              | map method getBool() is
            fn main() { mut m = {"a": 1} println(m.getLong("a")) }              | map method getLong() is
            fn main() { mut s = #{1} println(s) }                               | sets are
            fn main() { imut s = set() for v in s { println(v) } }              | for … in over sets is
            fn main() { imut a: any = {"a": 1} a[0] = 2 }                       | index assignment on any values is
            fn main() { imut n = {"xs": [1, 2]} push(n["xs"], 3) }              | push() on any values is
            """)
    void unsupportedMapConstructsAreRejected(String source, String construct) {
        assertRejected(source, construct);
    }

    @Test
    void methodCallOnStructTheBinderCannotTellIsRejected() {
        String decl = "struct Point { x: int }\nimpl Point {\n  fn new(x: int) -> Point { return Point { x: x } }\n"
                + "  fn sum(self) -> int { return self.x }\n}\n";
        assertRejected(decl + "fn mk() -> Point { return Point.new(1) }\n"
                + "fn main() { mut q: Point = null\n q = mk()\n println(q.sum()) }",
                "method calls on a struct whose type the binder cannot tell are");
        assertRejected(decl + "fn main() { imut a: any = Point.new(1)\n mut q: Point = a\n println(q.sum()) }",
                "method calls on a struct whose type the binder cannot tell are");
    }

    @Test
    void importsAreAcceptedAndModuleCodeIsCheckedInItsOwnFile(@TempDir java.nio.file.Path dir) throws Exception {
        java.nio.file.Files.writeString(dir.resolve("m.siyo"), "fn ok(x: int) -> int { x }\nfn f() {\n  println(#{1})\n}\n");
        java.nio.file.Path main = dir.resolve("main.siyo");
        java.nio.file.Files.writeString(main, "import \"m\"\nimport \"m\" as mm\nfn main() { println(m.ok(1) + mm.ok(2)) }\n");
        FrontendResult result = Frontend.analyze("main.siyo", main, java.nio.file.Files.readString(main));
        assertTrue(result.diagnostics().isEmpty(), result.diagnostics().toString());
        List<SourceDiagnostic> diagnostics = SubsetValidator.validate(result.program());
        assertEquals(1, diagnostics.size(), diagnostics.toString());
        assertEquals("m.siyo(3, 11): [llvm] sets are not supported by SiyoLLVM", diagnostics.get(0).format());
    }

    @Test
    void aQualifiedSymbolThatNamesNoSingleModuleMemberIsRejected(@TempDir java.nio.file.Path dir) throws Exception {
        // Every program the binder accepts resolves; this is the safety net
        // for a key that maps to no module member, or to two.
        java.nio.file.Files.writeString(dir.resolve("m.siyo"), "mut tag = 1\nfn ok(x: int) -> int { x }\n");
        java.nio.file.Path main = dir.resolve("main.siyo");
        java.nio.file.Files.writeString(main, "import \"m\"\nfn main() {\n  println(m.ok(1))\n  println(m.tag)\n}\n");
        siyollvm.frontend.LoweredProgram p = Frontend.analyze("main.siyo", main,
                java.nio.file.Files.readString(main)).program();
        siyollvm.frontend.LoweredProgram ambiguous = new siyollvm.frontend.LoweredProgram(p.units(), p.unitOf(),
                p.moduleFunctions(), java.util.Set.copyOf(p.moduleFunctions().keySet()), java.util.Map.of());
        List<String> diagnostics = SubsetValidator.validate(ambiguous).stream().map(SourceDiagnostic::format).toList();
        assertEquals(List.of(
                "main.siyo(3, 11): [llvm] calls to m.ok, which names no single module function, are not supported by SiyoLLVM",
                "main.siyo(4, 11): [llvm] m.tag, which names no module global, is not supported by SiyoLLVM"),
                diagnostics);
    }

    // StrictMath.pow is fdlibm's, which no C library function reproduces bit for bit.
    @Test
    void mathPowIsRejected() {
        String source = """
                import "std/math"
                fn main() {
                  println(math.pow(2.0, 10.0))
                  println(math.sqrt(4.0))
                }
                """;
        List<String> diagnostics = validate(source).stream().map(SourceDiagnostic::format).toList();
        assertEquals(List.of("v.siyo(3, 11): [llvm] std/math.pow() is not supported by SiyoLLVM"), diagnostics);
    }

    @Test
    void stdFunctionsWithoutANativeImplementationAreRejected() {
        String source = """
                import "std/io"
                import "std/strings"
                fn main() {
                  println(io.walk("."))
                  io.copyFile("a", "b")
                  println(strings.builder())
                  println(io.readFile("a") + strings.repeat("x", 2))
                }
                """;
        List<String> diagnostics = validate(source).stream().map(SourceDiagnostic::format).toList();
        assertEquals(List.of(
                "v.siyo(4, 11): [llvm] std/io.walk() is not supported by SiyoLLVM",
                "v.siyo(5, 3): [llvm] std/io.copyFile() is not supported by SiyoLLVM",
                "v.siyo(6, 11): [llvm] std/strings.builder() is not supported by SiyoLLVM"), diagnostics);
    }
}
