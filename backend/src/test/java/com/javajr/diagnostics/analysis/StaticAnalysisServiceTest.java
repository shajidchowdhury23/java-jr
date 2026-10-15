package com.javajr.diagnostics.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.javajr.diagnostics.AnalysisResult;
import com.javajr.diagnostics.Confidence;
import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.Severity;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StaticAnalysisServiceTest {

    private final StaticAnalysisService service = new StaticAnalysisService();

    private List<Diagnostic> analyze(String code) {
        return service.analyze(code).diagnostics();
    }

    private static Optional<Diagnostic> find(List<Diagnostic> found, String rule) {
        return found.stream().filter(d -> rule.equals(d.rule())).findFirst();
    }

    private static boolean has(List<Diagnostic> found, String rule) {
        return find(found, rule).isPresent();
    }

    // ---- no false alarms ------------------------------------------------------------------------

    @Test
    void cleanProgramHasNoFindings() {
        assertTrue(analyze("""
                public class Main {
                    public static void main(String[] args) {
                        System.out.println("Hello, Java Jr!");
                    }
                }
                """).isEmpty());
    }

    @Test
    void typicalProgramsAreNotFlagged() {
        List<Diagnostic> found = analyze("""
                import java.util.List;
                import java.util.concurrent.Executors;
                import java.util.stream.Collectors;

                public class Main {
                    public static void main(String[] args) {
                        List<Integer> numbers = List.of(12, 45, 68, 23);
                        List<Integer> evens = numbers.stream().filter(n -> n % 2 == 0).collect(Collectors.toList());
                        System.out.println(evens);

                        for (int i = 0; i < numbers.size(); i++) {
                            System.out.println(numbers.get(i));
                        }
                        for (int i = 1; i <= 3; i++) {
                            System.out.println("Item " + i);
                        }
                        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                            for (int i = 1; i <= 3; i++) {
                                int id = i;
                                executor.submit(() -> System.out.println("Task " + id));
                            }
                        }
                    }
                }
                """);
        assertTrue(found.isEmpty(), found.toString());
    }

    // ---- individual rules -----------------------------------------------------------------------

    @Test
    void reportsUnusedVariables() {
        List<Diagnostic> found = analyze("""
                public class Main {
                    public static void main(String[] args) {
                        int unused = 5;
                        int used = 2;
                        System.out.println(used);
                    }
                }
                """);

        assertEquals(1, found.size());
        Diagnostic d = found.get(0);
        assertEquals("unused-variable", d.rule());
        assertEquals(3, d.line());
        assertEquals(Severity.WARNING, d.severity());
        assertTrue(d.message().contains("unused"));
    }

    @Test
    void aVariableThatIsOnlyAssignedCountsAsUnused() {
        assertTrue(has(analyze("""
                public class Main {
                    public static void main(String[] args) {
                        int x = 1;
                        x = 2;
                    }
                }
                """), "unused-variable"));
    }

    @Test
    void reportsALoopThatNeverRuns() {
        List<Diagnostic> found = analyze("""
                public class Main {
                    public static void main(String[] args) {
                        for (int i = 0; i < 0; i++) {
                            System.out.println(i);
                        }
                    }
                }
                """);

        Diagnostic d = find(found, "loop-never-runs").orElseThrow();
        assertEquals(3, d.line());
        assertEquals(Severity.POTENTIAL_ISSUE, d.severity());
        assertEquals(Confidence.MEDIUM, d.confidence());
    }

    @Test
    void reportsACounterThatMovesTheWrongWay() {
        assertTrue(has(analyze("""
                public class Main {
                    public static void main(String[] args) {
                        for (int i = 0; i < 10; i--) {
                            System.out.println(i);
                        }
                    }
                }
                """), "loop-wrong-direction"));
    }

    @Test
    void reportsAnOffByOneOnArrays() {
        List<Diagnostic> found = analyze("""
                public class Main {
                    public static void main(String[] args) {
                        int[] nums = {1, 2, 3};
                        for (int i = 0; i <= nums.length; i++) {
                            System.out.println(nums[i]);
                        }
                    }
                }
                """);
        assertTrue(has(found, "off-by-one"));
    }

    @Test
    void doesNotReportOffByOneForLessThan() {
        assertFalse(has(analyze("""
                public class Main {
                    public static void main(String[] args) {
                        int[] nums = {1, 2, 3};
                        for (int i = 0; i < nums.length; i++) {
                            System.out.println(nums[i]);
                        }
                    }
                }
                """), "off-by-one"));
    }

    @Test
    void reportsLoopsWithNoWayOut() {
        assertTrue(has(analyze("""
                public class Main {
                    public static void main(String[] args) {
                        while (true) {
                        }
                    }
                }
                """), "infinite-loop"));
    }

    @Test
    void acceptsLoopsThatCanLeave() {
        List<Diagnostic> found = analyze("""
                public class Main {
                    static int find(int[] values) {
                        while (true) {
                            if (values.length > 0) {
                                return values[0];
                            }
                        }
                    }
                    public static void main(String[] args) {
                        int count = 0;
                        while (true) {
                            count++;
                            if (count > 3) {
                                break;
                            }
                        }
                        System.out.println(count + find(new int[] {1}));
                    }
                }
                """);
        assertFalse(has(found, "infinite-loop"), found.toString());
    }

    @Test
    void aBreakInsideAnInnerLoopDoesNotLeaveTheOuterLoop() {
        assertTrue(has(analyze("""
                public class Main {
                    public static void main(String[] args) {
                        while (true) {
                            for (int j = 0; j < 3; j++) {
                                break;
                            }
                        }
                    }
                }
                """), "infinite-loop"));
    }

    @Test
    void reportsAStraySemicolonAfterALoop() {
        assertTrue(has(analyze("""
                public class Main {
                    public static void main(String[] args) {
                        for (int i = 0; i < 3; i++);
                        System.out.println("done");
                    }
                }
                """), "empty-loop-body"));
    }

    @Test
    void reportsEmptyCatchBlocksButNotCommentedOnes() {
        List<Diagnostic> empty = analyze("""
                public class Main {
                    public static void main(String[] args) {
                        try {
                            Integer.parseInt("x");
                        } catch (Exception e) {
                        }
                    }
                }
                """);
        assertTrue(has(empty, "empty-catch"));

        List<Diagnostic> commented = analyze("""
                public class Main {
                    public static void main(String[] args) {
                        try {
                            Integer.parseInt("x");
                        } catch (Exception e) {
                            // intentionally ignored
                        }
                    }
                }
                """);
        assertFalse(has(commented, "empty-catch"));
    }

    @Test
    void reportsTextComparedWithDoubleEquals() {
        Diagnostic d = find(analyze("""
                public class Main {
                    public static void main(String[] args) {
                        String name = "bob";
                        if (name == "bob") {
                            System.out.println("hi");
                        }
                    }
                }
                """), "string-equality").orElseThrow();

        assertEquals(4, d.line());
        assertEquals(Confidence.HIGH, d.confidence());
    }

    @Test
    void reportsANullVariableThatIsUsed() {
        assertTrue(has(analyze("""
                public class Main {
                    public static void main(String[] args) {
                        String s = null;
                        System.out.println(s.length());
                    }
                }
                """), "null-variable"));
    }

    @Test
    void doesNotReportANullVariableThatIsCheckedOrAssigned() {
        assertFalse(has(analyze("""
                public class Main {
                    public static void main(String[] args) {
                        String s = null;
                        if (s != null) {
                            System.out.println(s.length());
                        }
                        String t = null;
                        t = "text";
                        System.out.println(t.length());
                    }
                }
                """), "null-variable"));
    }

    @Test
    void reportsConstantConditionsSelfComparisonsAndAssignmentsInConditions() {
        List<Diagnostic> found = analyze("""
                public class Main {
                    public static void main(String[] args) {
                        int x = 3;
                        boolean flag = false;
                        if (true) {
                            System.out.println("always");
                        }
                        if (x == x) {
                            System.out.println("same");
                        }
                        if (flag = true) {
                            System.out.println("assigned");
                        }
                    }
                }
                """);
        assertTrue(has(found, "constant-condition"));
        assertTrue(has(found, "self-comparison"));
        assertTrue(has(found, "assignment-in-condition"));
    }

    @Test
    void reportsAMainMethodWithTheWrongSignature() {
        assertTrue(has(analyze("""
                public class Main {
                    public void main(String[] args) {
                        System.out.println("hi");
                    }
                }
                """), "main-signature"));
    }

    @Test
    void acceptsStandardMainSignatures() {
        assertFalse(has(analyze("""
                public class Main {
                    public static void main(String... args) {
                        System.out.println("hi");
                    }
                }
                """), "main-signature"));
    }

    // ---- behaviour ------------------------------------------------------------------------------

    @Test
    void skipsCodeWithSyntaxErrors() {
        AnalysisResult result = service.analyze("public class Main { void f( }");

        assertFalse(result.parsed());
        assertTrue(result.diagnostics().isEmpty());
    }

    @Test
    void sortsFindingsByPosition() {
        List<Diagnostic> found = analyze("""
                public class Main {
                    public static void main(String[] args) {
                        int a = 1;
                        int b = 2;
                    }
                }
                """);

        assertEquals(2, found.size());
        assertTrue(found.get(0).line() < found.get(1).line());
    }
}