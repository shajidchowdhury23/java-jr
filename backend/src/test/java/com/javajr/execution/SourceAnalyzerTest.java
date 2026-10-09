package com.javajr.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SourceAnalyzerTest {

    @Test
    void usesThePublicClassName() {
        SourceInfo info = SourceAnalyzer.analyze("public class Student {}");
        assertEquals("Student.java", info.fileName());
        assertEquals("Student", info.mainClass());
    }

    @Test
    void usesTheFirstClassWhenNothingIsPublic() {
        SourceInfo info = SourceAnalyzer.analyze("class Hello {\n  public static void main(String[] a) {}\n}");
        assertEquals("Main.java", info.fileName());
        assertEquals("Hello", info.mainClass());
    }

    @Test
    void qualifiesTheMainClassWithItsPackage() {
        SourceInfo info = SourceAnalyzer.analyze("package com.demo;\npublic class App {}");
        assertEquals("App.java", info.fileName());
        assertEquals("com.demo.App", info.mainClass());
    }

    @Test
    void ignoresCommentedOutDeclarations() {
        SourceInfo info = SourceAnalyzer.analyze("// public class Fake {}\npublic class Real {}");
        assertEquals("Real", info.mainClass());
    }

    @Test
    void fallsBackToMain() {
        SourceInfo info = SourceAnalyzer.analyze("int x = 1;");
        assertEquals("Main.java", info.fileName());
        assertEquals("Main", info.mainClass());
    }
}