package com.javajr.controller;

import com.javajr.diagnostics.AnalysisResult;
import com.javajr.diagnostics.DiagnosticsService;
import com.javajr.dto.DiagnosticsResponse;
import com.javajr.dto.SourceCodeRequest;
import com.javajr.service.SourceCodeValidator;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class DiagnosticsController {

    private final DiagnosticsService diagnostics;
    private final SourceCodeValidator validator;

    public DiagnosticsController(DiagnosticsService diagnostics, SourceCodeValidator validator) {
        this.diagnostics = diagnostics;
        this.validator = validator;
    }

    @PostMapping("/diagnostics")
    @Operation(summary = "Instant static analysis (no sandbox needed): likely mistakes without running the code")
    public DiagnosticsResponse analyze(@Valid @RequestBody SourceCodeRequest request) {
        validator.validate(request.code());
        AnalysisResult result = diagnostics.analyze(request.code());
        String note = result.parsed()
                ? null
                : "Static analysis was skipped because the code has syntax errors. Run Debug to see the compiler's errors.";
        return new DiagnosticsResponse(result.parsed(), note, result.diagnostics());
    }
}