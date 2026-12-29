package com.sqlagent;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(ApiException.class)
    ResponseEntity<?> api(ApiException e) {
        return ResponseEntity.status(e.status).body(Map.of("error", e.getMessage()));
    }
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<?> invalid() { return ResponseEntity.badRequest().body(Map.of("error","Invalid JSON request.")); }
    @ExceptionHandler(Exception.class)
    ResponseEntity<?> unexpected(Exception e) {
        // Avoid reflecting SQL errors, credentials or provider responses to the client.
        return ResponseEntity.internalServerError().body(Map.of("error","Request failed. Check local service health and configuration."));
    }
}
