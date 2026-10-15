package com.javajr.execution;

import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.Severity;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns javac's text output into structured diagnostics. */
public final class JavacOutputParser {

    private static final Pattern HEADER =
            Pattern.compile("^(?:.*[/\\\\])?([\\w$]+\\.java):(\\d+): (error|warning): (.*)$");

    private JavacOutputParser() {
    }

    public static List<Diagnostic> parse(String output) {
        List<Diagnostic> result = new ArrayList<>();
        String[] lines = output.split("\\R", -1);

        for (int i = 0; i < lines.length; i++) {
            Matcher header = HEADER.matcher(lines[i]);
            if (!header.matches()) {
                continue;
            }
            int line = Integer.parseInt(header.group(2));
            Severity severity = "error".equals(header.group(3)) ? Severity.ERROR : Severity.WARNING;
            String message = header.group(4).trim();

            // javac prints: source line, then a caret line pointing at the column.
            int next = i + 1;
            int column = 1;
            if (next + 1 < lines.length && lines[next + 1].trim().equals("^")) {
                column = lines[next + 1].indexOf('^') + 1;
                next += 2;
            }

            // Optional extra lines such as "symbol: ..." and "location: ...".
            StringBuilder detail = new StringBuilder();
            while (next < lines.length && lines[next].startsWith("  ") && !HEADER.matcher(lines[next]).matches()) {
                if (detail.length() > 0) {
                    detail.append('\n');
                }
                detail.append(lines[next].trim());
                next++;
            }

            result.add(new Diagnostic(line, column, severity, message, detail.length() == 0 ? null : detail.toString(), null));
            i = next - 1;
        }
        return result;
    }
}