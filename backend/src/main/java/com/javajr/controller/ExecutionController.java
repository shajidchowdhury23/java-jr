package com.javajr.controller;

import com.javajr.dto.ExecutionAccepted;
import com.javajr.dto.ExecutionOutputResponse;
import com.javajr.dto.ExecutionResponse;
import com.javajr.dto.SourceCodeRequest;
import com.javajr.execution.ExecutionEvent;
import com.javajr.execution.ExecutionMode;
import com.javajr.execution.ExecutionRecord;
import com.javajr.execution.ExecutionService;
import com.javajr.security.ClientIdentity;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.javajr.dto.InputRequest;
import com.javajr.exception.ApiException;

@RestController
@RequestMapping("/api/v1")
public class ExecutionController {

    private final ExecutionService service;
    private final ClientIdentity clients;

    public ExecutionController(ExecutionService service, ClientIdentity clients) {
        this.service = service;
        this.clients = clients;
    }

    @PostMapping("/execute")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Compile and run a program in the sandbox")
    public ExecutionAccepted execute(@Valid @RequestBody SourceCodeRequest request, HttpServletRequest http) {
        return accepted(service.submit(request.code(), ExecutionMode.RUN, clients.of(http)));
    }

    @PostMapping("/compile")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Compile a program without running it")
    public ExecutionAccepted compile(@Valid @RequestBody SourceCodeRequest request, HttpServletRequest http) {
        return accepted(service.submit(request.code(), ExecutionMode.COMPILE, clients.of(http)));
    }

    @PostMapping("/debug")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Compile with all lint warnings, then run, collecting diagnostics")
    public ExecutionAccepted debug(@Valid @RequestBody SourceCodeRequest request, HttpServletRequest http) {
        return accepted(service.submit(request.code(), ExecutionMode.DEBUG, clients.of(http)));
    }

    @PostMapping("/stop/{id}")
    @Operation(summary = "Stop a running execution (idempotent)")
    public ExecutionAccepted stop(@PathVariable String id) {
        return accepted(service.stop(id));
    }


    @PostMapping("/executions/{id}/input")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Send typed input (and/or the end of the input) to a running program that reads System.in")
    public ExecutionAccepted input(@PathVariable String id, @Valid @RequestBody InputRequest request) {
        boolean noText = request.text() == null || request.text().isEmpty();
        if (noText && !request.endOfInput()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_INPUT", "There is nothing to send.");
        }
        service.sendInput(id, request.text(), request.endOfInput());
        return accepted(service.get(id));
    }


    @GetMapping("/executions/{id}")
    @Operation(summary = "Current state and aggregated output of an execution")
    public ExecutionResponse get(@PathVariable String id) {
        return service.get(id).toResponse();
    }

    @GetMapping("/executions/{id}/output")
    @Operation(summary = "Events (output chunks and status changes) after a sequence number")
    public ExecutionOutputResponse output(@PathVariable String id, @RequestParam(defaultValue = "0") long after) {
        ExecutionRecord record = service.get(id);
        long from = Math.max(after, 0);
        List<ExecutionEvent> events = record.eventsAfter(from);
        long lastSeq = events.isEmpty() ? from : events.get(events.size() - 1).seq();
        return new ExecutionOutputResponse(record.id(), record.getStatus(), record.isTerminal(), events, lastSeq);
    }

    private static ExecutionAccepted accepted(ExecutionRecord record) {
        return new ExecutionAccepted(record.id(), record.getStatus());
    }
}