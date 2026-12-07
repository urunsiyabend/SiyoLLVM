package siyollvm.nativegate;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import siyollvm.Compiler;
import siyollvm.TestPaths;
import siyollvm.toolchain.Clang;
import siyollvm.toolchain.RuntimeSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The runtime's UTF-16 offset index (R3; "UTF-16 offset index" in siyo_rt.c): byte offsets kept
 * every 64 UTF-16 units of a non-ASCII string, in malloc'd memory keyed by the string's header,
 * cleared at every collection.
 *
 * <p>{@link #cLevel} links {@code src/test/resources/strindex/string_index_test.c} with the runtime:
 * exact {@code index_scan_units} counts (building and extending checkpoints included), every
 * substring and {@code s[i]} compared with a reference computed from the units (a pair across a
 * checkpoint, a checkpoint inside every pair, lone surrogates at and before checkpoints, embedded
 * NULs, begin == end, end == length, out of range), aliases (a substring sharing its parent's bytes,
 * two headers over the same bytes, a buffer extended in place while an older header is indexed), and
 * the collector (an indexed string is still reclaimed; a new string whose header lands at its address
 * starts with no checkpoints and reads its own content).
 *
 * <p>{@link #corpusCaseUnderStress} runs the corpus case {@code string_index_scaling} (expectations
 * from the JVM reference, exception messages included) without stress and under
 * {@code SIYO_GC_STRESS} 1, 2 and 5, where collections clear the index between and inside index
 * operations.
 */
@Tag("native")
class RuntimeStringIndexNativeTest {
    private static Clang clang;

    @BeforeAll
    static void requireClang() throws Exception {
        clang = NativeRunner.clang();
    }

    private static Path work(String name) throws Exception {
        return Files.createDirectories(TestPaths.tempRoot().resolve("runtime-string-index").resolve(name));
    }

    @Test
    void cLevel() throws Exception {
        Path work = work("c");
        Path runtime = RuntimeSource.writeTo(work);
        Path test = work.resolve("string_index_test.c");
        Files.copy(TestPaths.projectDir().resolve("src/test/resources/strindex/string_index_test.c"), test,
                StandardCopyOption.REPLACE_EXISTING);
        Path exe = work.resolve("string_index_test");
        List<String> command = new ArrayList<>(List.of(clang.executable().toString(), "-O1", "-std=c11", "-Wall",
                "-Wextra", "-Werror", "-I", work.toString(), test.toString(), runtime.toString(), "-pthread", "-o",
                exe.toString()));
        NativeRunner.Run build = NativeRunner.run(command, work, Map.of());
        assertEquals("", build.stderr(), "build");
        assertEquals(0, build.exitCode());

        NativeRunner.Run run = NativeRunner.run(List.of(exe.toString()), work, Map.of("SIYO_RT_STATS", "1"));
        String stdout = new String(run.stdout(), StandardCharsets.UTF_8);
        assertFalse(stdout.contains("FAIL"), stdout);
        assertTrue(stdout.endsWith("done 0\n"), stdout);
        assertEquals(0, run.exitCode(), stdout + run.stderr());
        Matcher stats = RuntimeStatsNativeTest.STATS.matcher(run.stderr().strip());
        assertTrue(stats.matches(), run.stderr());
        assertTrue(Long.parseLong(stats.group(1)) >= 21, "collections: " + run.stderr());
        assertTrue(stdout.lines().filter(l -> l.startsWith("ok ")).count() >= 60, stdout);
    }

    @Test
    void corpusCaseUnderStress() throws Exception {
        Path source = TestPaths.projectDir().resolve("src/test/resources/native/string_index_scaling.siyo");
        byte[] expected = Files.readAllBytes(source.resolveSibling("string_index_scaling.expected"));
        Compiler.IrResult ir = Compiler.toIr(source.getFileName().toString(), source.toAbsolutePath(),
                Files.readString(source));
        assertTrue(ir.diagnostics().isEmpty(), ir.diagnostics().toString());
        Path work = work("corpus");
        Path ll = work.resolve("string_index_scaling.ll");
        Files.writeString(ll, ir.ir(), StandardCharsets.UTF_8);
        Path exe = work.resolve("string_index_scaling");
        clang.compile(ll, exe);

        NativeRunner.Run plain = NativeRunner.run(List.of(exe.toString()), work,
                Map.of("LC_ALL", "C", "SIYO_RT_STATS", "1"));
        assertArrayEquals(expected, plain.stdout(), "without stress");
        assertEquals(0, plain.exitCode(), plain.stderr());
        Matcher plainStats = RuntimeStatsNativeTest.STATS.matcher(plain.stderr().strip());
        assertTrue(plainStats.matches(), plain.stderr());
        assertTrue(Long.parseLong(plainStats.group(4)) > 0, "index_scan_units: " + plain.stderr());

        for (String stress : List.of("1", "2", "5")) {
            NativeRunner.Run run = NativeRunner.run(List.of(exe.toString()), work,
                    Map.of("LC_ALL", "C", "SIYO_GC_STRESS", stress, "SIYO_RT_STATS", "1"));
            assertArrayEquals(expected, run.stdout(), "SIYO_GC_STRESS=" + stress);
            assertEquals(0, run.exitCode(), run.stderr());
            Matcher stats = RuntimeStatsNativeTest.STATS.matcher(run.stderr().strip());
            assertTrue(stats.matches(), run.stderr());
            assertTrue(Long.parseLong(stats.group(1)) >= 1000, "collections under stress " + stress + ": "
                    + run.stderr());
        }
    }
}
