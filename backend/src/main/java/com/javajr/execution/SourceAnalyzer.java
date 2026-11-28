package com.javajr.execution;

import com.javajr.exception.ApiException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;

/** Works out the file name and main class from the source text. */
public final class SourceAnalyzer {

    private static final String ID = "[A-Za-z_$][A-Za-z0-9_$]*";
    private static final Pattern PUBLIC_TYPE = Pattern.compile(
            "\\bpublic\\s+(?:(?:final|abstract|sealed|non-sealed|strictfp)\\s+)*(?:class|interface|enum|record)\\s+(" + ID + ")");
    private static final Pattern TOP_LEVEL_TYPE = Pattern.compile(
            "(?m)^\\s*(?:(?:final|abstract|sealed|strictfp)\\s+)*(?:class|record|enum|interface)\\s+(" + ID + ")");
    private static final Pattern PACKAGE = Pattern.compile(
            "(?m)^\\s*package\\s+(" + ID + "(?:\\." + ID + ")*)\\s*;");
    private static final int MAX_NAME_LENGTH = 100;

    private static final Pattern STANDARD_INPUT = Pattern.compile("\\bSystem\\s*\\.\\s*in\\b");

    private SourceAnalyzer() {
    }

    public static SourceInfo analyze(String code) {
        String clean = stripComments(code);

        String type;
        String fileName;
        Matcher publicType = PUBLIC_TYPE.matcher(clean);
        if (publicType.find()) {
            type = publicType.group(1);
            fileName = type + ".java";
        } else {
            Matcher anyType = TOP_LEVEL_TYPE.matcher(clean);
            type = anyType.find() ? anyType.group(1) : "Main";
            fileName = "Main.java";
        }
        if (type.length() > MAX_NAME_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SOURCE", "The class name is too long.");
        }

        Matcher pkg = PACKAGE.matcher(clean);
        String mainClass = pkg.find() ? pkg.group(1) + "." + type : type;
        return new SourceInfo(fileName, mainClass, STANDARD_INPUT.matcher(clean).find());
    }

    private static String stripComments(String code) {
        return code.replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("(?m)//.*$", " ");
    }
}