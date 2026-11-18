package com.ashwin.jsf.idp.controller;

import java.util.Map;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<?> application(ResponseStatusException failure) {
        return error(failure.getStatusCode());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<?> versionConflict() { return error(HttpStatus.CONFLICT); }

    private ResponseEntity<?> error(HttpStatusCode status) {
        String message = switch (status.value()) {
            case 400 -> "Check the submitted fields.";
            case 401 -> "Sign-in failed or your session has expired.";
            case 403 -> "Access denied.";
            case 404 -> "Application unavailable.";
            case 409 -> "The record is unavailable or has changed.";
            case 429 -> "Too many requests. Try again in a minute.";
            default -> "The service could not complete the request.";
        };
        return ResponseEntity.status(status).body(Map.of("error", HttpStatus.valueOf(status.value()).name().toLowerCase(java.util.Locale.ROOT),
                "message", message, "requestId", UUID.randomUUID().toString()));
    }
}
