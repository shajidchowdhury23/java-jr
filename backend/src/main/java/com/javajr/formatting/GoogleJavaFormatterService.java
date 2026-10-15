package com.javajr.formatting;

import com.google.googlejavaformat.java.Formatter;
import com.google.googlejavaformat.java.FormatterException;
import com.google.googlejavaformat.java.JavaFormatterOptions;
import com.javajr.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Formats with google-java-format (a real parser, so program meaning is never changed).
 * AOSP style = 4-space indentation, which matches what beginners see in most tutorials.
 */
@Service
public class GoogleJavaFormatterService implements FormatterService {

    private final Formatter formatter = new Formatter(
            JavaFormatterOptions.builder().style(JavaFormatterOptions.Style.AOSP).build());

    @Override
    public FormatResult format(String code) {
        try {
            String formatted = formatter.formatSource(code);
            return new FormatResult(formatted, !formatted.equals(code));
        } catch (FormatterException e) {
            throw new ApiException(HttpStatus.valueOf(422), "FORMAT_SYNTAX_ERROR", describe(e));
        } catch (StackOverflowError e) {
            throw new ApiException(HttpStatus.valueOf(422), "FORMAT_TOO_COMPLEX",
                    "The code is too deeply nested to format.");
        }
    }

    private static String describe(FormatterException e) {
        return e.diagnostics().stream()
                .findFirst()
                .map(diagnostic -> "Cannot format the code: " + diagnostic)
                .orElse("Cannot format the code: it has a syntax error.");
    }
}