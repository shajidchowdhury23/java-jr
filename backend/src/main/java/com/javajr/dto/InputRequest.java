package com.javajr.dto;

import jakarta.validation.constraints.Size;

/** Input for a running program: text to send (include the newline), and/or the end of the input. */
public record InputRequest(@Size(max = 8192) String text, boolean endOfInput) {
}