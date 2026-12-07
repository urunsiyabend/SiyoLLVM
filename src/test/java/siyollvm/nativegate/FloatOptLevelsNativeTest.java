package siyollvm.nativegate;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import siyollvm.TestPaths;
import siyollvm.toolchain.Clang;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every float corpus case ({@code src/test/resources/native/float_*}) and the
 * {@code modules_float} module case, built at {@code -O0}, the default
 * {@code -O1} and {@code -O2}: each build must match the same expectations.
 * float semantics must not depend on the optimiser, so no constant folding,
 * contraction or libcall lowering may change a result (at {@code -O0} nothing
 * is folded, so every operation runs as emitted, and at {@code -O2} more is).
 */
@Tag("native")
class FloatOptLevelsNativeTest {
    private static final List<String> LEVELS = List.of("-O0", Clang.DEFAULT_OPTIMIZATION, "-O2");

    private static Clang clang;

    @BeforeAll
    static void requireClang() throws Exception {
        clang = NativeRunner.clang();
    }

    @TestFactory
    Stream<DynamicTest> floatCasesAtEveryLevel() throws Exception {
        Path corpus = TestPaths.projectDir().resolve("src/test/resources/native");
        List<Map.Entry<String, Path>> cases = new ArrayList<>();
        for (Path source : NativeRunner.programsIn(corpus)) {
            String name = source.getFileName().toString().replace(".siyo", "");
            if (name.startsWith("float_")) cases.add(Map.entry(name, source));
        }
        assertTrue(cases.size() >= 19, "expected the float corpus, found " + cases);
        Path module = TestPaths.projectDir().resolve("src/test/resources/modules/modules_float/main.siyo");
        assertTrue(Files.isRegularFile(module), "missing " + module);
        cases.add(Map.entry("modules_float", module));

        List<DynamicTest> tests = new ArrayList<>();
        for (String level : LEVELS) {
            for (Map.Entry<String, Path> c : cases) {
                tests.add(DynamicTest.dynamicTest(c.getKey() + " " + level, () -> NativeRunner.buildRunAndCompare(
                        clang, c.getValue(), c.getKey(), "float-opt" + level, Map.of(), level)));
            }
        }
        return tests.stream();
    }
}
