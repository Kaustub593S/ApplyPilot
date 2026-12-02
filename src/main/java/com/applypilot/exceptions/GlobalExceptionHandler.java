package com.applypilot.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<Map<String, Object>> notFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(404).body(Map.of("error", ex.getMessage()));
    }
    @ExceptionHandler(EmailAlreadyUsedException.class)
    ResponseEntity<Map<String, Object>> emailExists(EmailAlreadyUsedException ex) {
        return ResponseEntity.status(400).body(Map.of("error", ex.getMessage()));
    }
    @ExceptionHandler(DuplicateApplicationException.class)
    ResponseEntity<Map<String, Object>> applicationExists(DuplicateApplicationException ex) {
        return ResponseEntity.status(400).body(Map.of("error", ex.getMessage()));
    }
    @ExceptionHandler(IllegalStatusTransitionException.class)
    ResponseEntity<Map<String, Object>> applicationExists(IllegalStatusTransitionException ex) {
        return ResponseEntity.status(400).body(Map.of("error", ex.getMessage()));
    }


    @ExceptionHandler(InvalidCredentialsException.class)
    ResponseEntity<Map<String, Object>> invalidCredentials(InvalidCredentialsException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> invalid(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(f -> fields.put(f.getField(), f.getDefaultMessage()));
        return ResponseEntity.badRequest().body(Map.of("error", "Validation failed", "fields", fields));
    }
}
