package com.javajr.dto;

import com.javajr.diagnostics.Diagnostic;
import java.util.List;

/** analyzed is false when the code has syntax errors; note then explains why nothing was checked. */
public record DiagnosticsResponse(boolean analyzed, String note, List<Diagnostic> diagnostics) {
}