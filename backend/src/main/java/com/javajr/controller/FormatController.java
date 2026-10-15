package com.javajr.controller;

import com.javajr.dto.FormatResponse;
import com.javajr.dto.SourceCodeRequest;
import com.javajr.formatting.FormatResult;
import com.javajr.formatting.FormatterService;
import com.javajr.service.SourceCodeValidator;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class FormatController {

    private final FormatterService formatter;
    private final SourceCodeValidator validator;

    public FormatController(FormatterService formatter, SourceCodeValidator validator) {
        this.formatter = formatter;
        this.validator = validator;
    }

    @PostMapping("/format")
    @Operation(summary = "Format Java source code")
    public FormatResponse format(@Valid @RequestBody SourceCodeRequest request) {
        validator.validate(request.code());
        FormatResult result = formatter.format(request.code());
        return new FormatResponse(result.formatted(), result.changed());
    }
}