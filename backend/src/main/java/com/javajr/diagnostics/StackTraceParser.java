package com.javajr.diagnostics;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds an uncaught exception (or a launcher error) in a program's standard error output. */
public final class StackTraceParser {

    private static final int MAX_TRACE_CHARS = 8000;

    private static final Pattern EXCEPTION_HEADER =
            Pattern.compile("^Exception in thread \"[^\"]*\" (.*)$", Pattern.MULTILINE);
    private static final Pattern TYPE_AND_MESSAGE = Pattern.compile("^([\\w$.]+)(?::\\s?(.*))?$");
    private static final Pattern MAIN_NOT_FOUND =
            Pattern.compile("^Error: Main method not found in class ([\\w$.]+)", Pattern.MULTILINE);
    private static final Pattern CLASS_NOT_FOUND =
            Pattern.compile("^Error: Could not find or load main class ([\\w$.]+)", Pattern.MULTILINE);

    private StackTraceParser() {
    }

    public static Optional<RuntimeError> parse(String stderr, String fileName) {
        if (stderr == null || stderr.isBlank()) {
            return Optional.empty();
        }

        Matcher header = EXCEPTION_HEADER.matcher(stderr);
        if (header.find()) {
            String rest = header.group(1).strip();
            Matcher typeAndMessage = TYPE_AND_MESSAGE.matcher(rest);
            String type = rest;
            String message = null;
            if (typeAndMessage.matches()) {
                type = typeAndMessage.group(1);
                message = typeAndMessage.group(2);
            }

            String trace = limit(stderr.substring(header.start()).strip());
            Integer line = firstLineInFile(trace, fileName);
            return Optional.of(new RuntimeError(type, message, line, trace,
                    ErrorExplainer.explainException(type, message, trace)));
        }

        Matcher mainMissing = MAIN_NOT_FOUND.matcher(stderr);
        if (mainMissing.find()) {
            return Optional.of(launcherError("MainMethodNotFound",
                    "Main method not found in class " + mainMissing.group(1), stderr));
        }
        Matcher classMissing = CLASS_NOT_FOUND.matcher(stderr);
        if (classMissing.find()) {
            return Optional.of(launcherError("MainClassNotFound",
                    "Could not find or load main class " + classMissing.group(1), stderr));
        }
        return Optional.empty();
    }

    private static RuntimeError launcherError(String type, String message, String stderr) {
        return new RuntimeError(type, message, null, limit(stderr.strip()),
                ErrorExplainer.explainException(type, message, stderr));
    }

    /** The first stack frame that belongs to the user's own file (skips JDK frames). */
    private static Integer firstLineInFile(String trace, String fileName) {
        Matcher frame = Pattern.compile("\\(" + Pattern.quote(fileName) + ":(\\d+)\\)").matcher(trace);
        return frame.find() ? Integer.valueOf(frame.group(1)) : null;
    }

    private static String limit(String text) {
        return text.length() <= MAX_TRACE_CHARS ? text : text.substring(0, MAX_TRACE_CHARS) + "\n...";
    }
}