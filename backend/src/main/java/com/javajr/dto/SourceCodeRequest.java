package com.javajr.dto;

import jakarta.validation.constraints.NotNull;

/** Request body shared by the compile / execute / format / diagnostics endpoints (added in later phases). */
public record SourceCodeRequest(@NotNull(message = "code is required") String code) {
}