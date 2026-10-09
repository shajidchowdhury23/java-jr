package com.javajr.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.Severity;
import java.util.List;
import org.junit.jupiter.api.Test;

class JavacOutputParserTest {

    @Test
    void parsesAMissingSemicolon() {
        String output = "Main.java:3: error: ';' expected\n"
                + "        System.out.println(\"Hello\")\n"
                + " ".repeat(35) + "^\n"
                + "1 error\n";

        List<Diagnostic> result = JavacOutputParser.parse(output);

        assertEquals(1, result.size());
        Diagnostic d = result.get(0);
        assertEquals(3, d.line());
        assertEquals(36, d.column());
        assertEquals(Severity.ERROR, d.severity());
        assertEquals("';' expected", d.message());
        assertNull(d.detail());
    }

    @Test
    void parsesSymbolDetails() {
        String output = "Main.java:4: error: cannot find symbol\n"
                + "        int y = x;\n"
                + " ".repeat(16) + "^\n"
                + "  symbol:   variable x\n"
                + "  location: class Main\n"
                + "1 error\n";

        Diagnostic d = JavacOutputParser.parse(output).get(0);

        assertEquals("cannot find symbol", d.message());
        assertEquals(17, d.column());
        assertTrue(d.detail().contains("symbol:   variable x"));
        assertTrue(d.detail().contains("location: class Main"));
    }

    @Test
    void parsesSeveralDiagnosticsAndWarnings() {
        String output = "/workspace/Main.java:2: warning: something odd\n"
                + "  code\n"
                + "  ^\n"
                + "Main.java:5: error: oops\n"
                + "  more\n"
                + "  ^\n"
                + "1 error\n1 warning\n";

        List<Diagnostic> result = JavacOutputParser.parse(output);

        assertEquals(2, result.size());
        assertEquals(Severity.WARNING, result.get(0).severity());
        assertEquals(Severity.ERROR, result.get(1).severity());
        assertEquals(5, result.get(1).line());
    }

    @Test
    void returnsNothingForUnrelatedText() {
        assertTrue(JavacOutputParser.parse("Note: Some input files use unchecked operations.\n").isEmpty());
    }
}