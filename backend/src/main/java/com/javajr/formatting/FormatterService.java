package com.javajr.formatting;

public interface FormatterService {

    /** Returns the formatted source. Throws ApiException (422) if the code cannot be parsed. */
    FormatResult format(String code);
}