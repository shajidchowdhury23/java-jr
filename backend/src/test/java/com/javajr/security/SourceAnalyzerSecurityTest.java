package com.javajr.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.javajr.exception.ApiException;
import com.javajr.execution.SourceAnalyzer;
import com.javajr.execution.SourceInfo;
import com.javajr.sandbox.DockerCommands;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Defence in depth: whatever the source text says, the names that reach the sandbox commands stay safe. */
class SourceAnalyzerSecurityTest {

    private static final List<String> HOSTILE_SOURCES = List.of(
            "public class ../../etc/passwd { }",
            "public class Main; rm -rf / { }",
            "public class $(touch pwned) { }",
            "public class `id` { }",
            "package ../../x; public class Main { }",
            "package a;b; public class Main { }",
            "class A\" -cp /etc Main { }",
            "public class \u00c9vil { }",
            "public class " + "A".repeat(500) + " { }",
            "public class Main\u0000 { }",
            "/* public class Fake */ // package evil;\npublic class Real { }",
            "");

    @Test
    void hostileSourceNeverProducesAnUnsafeFileOrClassName() {
        for (String source : HOSTILE_SOURCES) {
            try {
                SourceInfo info = SourceAnalyzer.analyze(source);

                assertTrue(info.fileName().matches("[A-Za-z_$][A-Za-z0-9_$]*\\.java"), "file name for: " + source);
                assertDoesNotThrow(() -> DockerCommands.javac(info.fileName()), "javac for: " + source);
                assertDoesNotThrow(() -> DockerCommands.java(info.mainClass()), "java for: " + source);
            } catch (ApiException refusedUpFront) {
                // Rejecting the source outright is just as good.
            }
        }
    }

    @Test
    void hostileFileAndClassNamesAreRefusedByTheCommandBuilder() {
        for (String name : List.of("../Evil.java", "a b.java", "x;y.java", "Evil.java; ls", "")) {
            org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                    () -> DockerCommands.javac(name), name);
        }
        for (String name : List.of("Main; rm -rf /", "a b", "../Main", "Main$(id)", "")) {
            org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                    () -> DockerCommands.java(name), name);
        }
    }
}