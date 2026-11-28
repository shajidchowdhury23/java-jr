package com.javajr.diagnostics;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns technical error messages into explanations a beginner can act on. */
public final class ErrorExplainer {

    private static final Pattern INDEX_OUT_OF_BOUNDS =
            Pattern.compile("Index (-?\\d+) out of bounds for length (\\d+)");
    private static final Pattern BAD_NUMBER_TEXT = Pattern.compile("For input string: \"(.*)\"");
    private static final Pattern LINT_CATEGORY = Pattern.compile("^\\[([\\w-]+)]");

    private record Rule(Pattern pattern, String text) {
        static Rule of(String regex, String text) {
            return new Rule(Pattern.compile(regex), text);
        }
    }

    /** {1}, {2} in the text are replaced by the regex groups. First matching rule wins. */
    private static final List<Rule> COMPILE_RULES = List.of(
            Rule.of("^';' expected",
                    "A statement is missing its ending semicolon (;). Add one at the end of the line shown, or of the line just above it."),
            Rule.of("^reached end of file while parsing",
                    "A closing brace } is missing: the file ended before every block was closed. Check that each { has a matching }."),
            Rule.of("^'[(){}\\[\\]]' expected",
                    "A bracket is missing or does not match. Count your opening and closing brackets ( ) { } [ ] near this line."),
            Rule.of("^class, interface, enum, or record expected",
                    "Some code sits outside any class. This is often caused by an extra closing brace } above this line."),
            Rule.of("^<identifier> expected",
                    "A name is missing here. Statements such as System.out.println(...) must be written inside a method, not directly inside the class."),
            Rule.of("^invalid method declaration; return type required",
                    "Every method needs a return type (use void if it returns nothing). A constructor must have exactly the same name as its class."),
            Rule.of("^cannot find symbol",
                    "Java does not know this name. Check the spelling and capital letters, make sure the variable is declared before it is used and is in scope, and import the class if it comes from java.util or another package."),
            Rule.of("^incompatible types: possible lossy conversion from (\\w+) to (\\w+)",
                    "Converting a {1} to a {2} can lose information, such as the decimal part. Use a cast like ({2}) value if that is what you want, or store the result in a {1} variable."),
            Rule.of("^incompatible types",
                    "A value of one type is used where a different type is needed. Make the types match, or convert the value first."),
            Rule.of("^missing return statement",
                    "This method promises to return a value, but some path through it ends without a return. Make sure every path ends with return."),
            Rule.of("^variable (\\w+) might not have been initialized",
                    "The variable '{1}' is used before it has been given a value. Assign a value first, on every path that reaches this line."),
            Rule.of("^variable (\\w+) is already defined",
                    "A variable named '{1}' already exists in this scope. Rename one of them, or remove the second declaration."),
            Rule.of("^unreachable statement",
                    "This code can never run, for example because it comes after a return, a break, or an endless loop."),
            Rule.of("^non-static (method|variable) .* cannot be referenced from a static context",
                    "main is static, so it cannot use non-static members directly. Create an object with new and use it, or make the member static."),
            Rule.of("^class (\\w+) is public, should be declared in a file named",
                    "Only one public class is allowed per file. Remove the word public from the other classes."),
            Rule.of("^unclosed string literal",
                    "A text value starts with a double quote \" but does not end on the same line. Add the closing quote."),
            Rule.of("^illegal start of expression",
                    "Something is in the wrong place. This is often a missing bracket or semicolon just above this line."),
            Rule.of("^illegal start of type",
                    "Something is in the wrong place, often a statement outside a method or a missing closing brace above."),
            Rule.of("^not a statement",
                    "This line is not a complete instruction. Did you mean to assign a value, or call a method?"),
            Rule.of("^'else' without 'if'",
                    "An else has no matching if. Check the braces and make sure there is no stray semicolon after the if condition."),
            Rule.of("^bad operand types for binary operator",
                    "This operator cannot be used with these two types. For example, compare text with .equals() instead of == or <."),
            Rule.of("^incomparable types",
                    "These two values have types that cannot be compared with each other."),
            Rule.of("^unreported exception",
                    "This code can throw a checked exception. Wrap it in try/catch, or add throws to the method declaration."),
            Rule.of("^package (.+) does not exist",
                    "The import points to a package that is not available. Check the spelling. Only the standard Java library is available in Java Jr."),
            Rule.of("^(?:method|constructor) (\\w+) in class (\\w+) cannot be applied to given types",
                    "'{1}' was called with the wrong number or types of arguments. The lines below show what it requires and what you gave."),
            Rule.of("^(\\w+) cannot be dereferenced",
                    "Primitive types such as int, double and char have no methods. Use the matching class (Integer, Double, Character) or compare with ==."),
            Rule.of("^cannot assign a value to final variable (\\w+)",
                    "'{1}' is final, so it can be given a value only once. Remove final, or do not assign to it again."),
            Rule.of("^array required, but (\\w+) found",
                    "Square brackets [ ] can only be used on arrays, but this value is a {1}."));

    private static final Map<String, String> LINT_TEXT = Map.of(
            "rawtypes", "A generic type (like List) is used without saying what it holds. Write List<String>, or the right type, so the compiler can check your code.",
            "unchecked", "The compiler cannot confirm this generic operation is type-safe, usually because a raw type like List is used. Add the type, such as List<String>.",
            "deprecation", "This method or class is outdated. The documentation usually names a newer alternative.",
            "fallthrough", "This switch case continues into the next one because it has no break. Add break if that is not intended.",
            "divzero", "This divides by the constant 0, which will fail when the program runs.",
            "empty", "There is an empty statement (a stray ;) right after an if or a loop, so the next line is not controlled by it.",
            "cast", "This cast is not needed, because the value already has that type.",
            "static", "A static member is being used through an object. Use the class name instead.",
            "serial", "A Serializable class has no serialVersionUID. This is safe to ignore in small programs.");

    private ErrorExplainer() {
    }

    /** Adds an explanation to a compiler diagnostic when one is known. */
    public static Diagnostic enrich(Diagnostic diagnostic) {
        String text = diagnostic.severity() == Severity.WARNING
                ? explainWarning(diagnostic.message())
                : explainCompileError(diagnostic.message());
        return text == null ? diagnostic : diagnostic.withExplanation(text);
    }

    public static String explainCompileError(String message) {
        for (Rule rule : COMPILE_RULES) {
            Matcher matcher = rule.pattern().matcher(message);
            if (matcher.find()) {
                String text = rule.text();
                for (int group = 1; group <= matcher.groupCount(); group++) {
                    text = text.replace("{" + group + "}", String.valueOf(matcher.group(group)));
                }
                return text;
            }
        }
        return null;
    }

    public static String explainWarning(String message) {
        Matcher matcher = LINT_CATEGORY.matcher(message);
        return matcher.find() ? LINT_TEXT.get(matcher.group(1)) : null;
    }

    public static String explainException(String type, String message, String stackTrace) {
        String name = type.substring(type.lastIndexOf('.') + 1);
        String text = message == null ? "" : message;

        return switch (name) {
            case "ArithmeticException" -> text.contains("by zero")
                    ? "You divided a whole number by zero, which is not allowed in Java. Check that the divisor is not 0 before dividing."
                    : "An arithmetic operation failed. Check the numbers used on the line shown.";
            case "NullPointerException" ->
                    "Your code used a variable that holds no object (it is null) as if it did, for example by calling a method on it. Check where the variable gets its value, and test it for null before using it.";
            case "ArrayIndexOutOfBoundsException", "IndexOutOfBoundsException" -> indexExplanation("items", text);
            case "StringIndexOutOfBoundsException" -> indexExplanation("characters", text);
            case "NumberFormatException" -> numberFormatExplanation(text);
            case "ClassCastException" ->
                    "An object was treated as a type it does not have. Check that the value really is of the type you cast it to.";
            case "IllegalArgumentException" ->
                    "A method received a value it does not accept. The message shows what was wrong.";
            case "IllegalStateException" ->
                    "A method was called at a time when the object was not ready for it. The message shows what was wrong.";
            case "ConcurrentModificationException" ->
                    "A collection was changed while a loop was going through it. Collect the changes and apply them after the loop, or use an Iterator and its remove() method.";
            case "NoSuchElementException" -> stackTrace != null && stackTrace.contains("java.util.Scanner")
            ? "The program tried to read input, but there was none left. While it runs, type each answer into the input box under the terminal and press Enter when the program asks for it."
                    : "The program asked for an item that is not there, for example from an empty collection or iterator.";
            case "InputMismatchException" ->
                    "The input was not the type the program asked for, for example text where a number was expected.";
            case "StackOverflowError" ->
                    "A method kept calling itself (or another method kept calling it back) without stopping, until the call stack ran out of space. Check that your recursion has a base case that ends it.";
            case "OutOfMemoryError" ->
                    "The program tried to use more memory than it is allowed. Look for loops that never end and keep adding to a list, or for very large arrays.";
            case "NegativeArraySizeException" -> "An array was created with a negative size. Sizes must be 0 or more.";
            case "UnsupportedOperationException" ->
                    "The program tried to change something that cannot be changed, for example adding to a list made with List.of(...), which is read-only.";
            case "FileNotFoundException", "NoSuchFileException" ->
                    "The program tried to open a file that does not exist. Java Jr runs in an isolated sandbox that has no files.";
            case "MainMethodNotFound" ->
                    "Java could not find a main method to start your program. Add public static void main(String[] args) inside your class.";
            case "MainClassNotFound" ->
                    "Java could not find the class to run. Check the class name and that the code compiles.";
            default -> "Your program stopped because of an unhandled " + name
                    + ". The message and the line number show where it happened.";
        };
    }

    private static String indexExplanation(String things, String message) {
        Matcher matcher = INDEX_OUT_OF_BOUNDS.matcher(message);
        if (matcher.find()) {
            int index = Integer.parseInt(matcher.group(1));
            int length = Integer.parseInt(matcher.group(2));
            String valid = length == 0 ? "none, because it is empty" : "0 to " + (length - 1);
            return "You used position " + index + ", but there are only " + length + " " + things
                    + ", so the valid positions are " + valid + ".";
        }
        return "You used a position that does not exist. Valid positions run from 0 to length - 1.";
    }

    private static String numberFormatExplanation(String message) {
        Matcher matcher = BAD_NUMBER_TEXT.matcher(message);
        String shown = matcher.find() ? "The text \"" + matcher.group(1) + "\"" : "The text";
        return shown + " cannot be converted to a number. Check that it contains only digits, with no spaces or letters.";
    }
}