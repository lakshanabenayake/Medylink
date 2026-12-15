package com.pm.patientservice.exception;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.slf4j.LoggerFactory;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<?> fields(MethodArgumentNotValidException e) {
        Map<String,String> result = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(err ->
            result.putIfAbsent(err.getField(),err.getDefaultMessage()));
        return ResponseEntity.badRequest().body(result);
    }
    @ExceptionHandler({EmailAlreadyExistsException.class, PatientNotFoundException.class,
        DateTimeParseException.class})
    ResponseEntity<?> business(RuntimeException e) {
        LoggerFactory.getLogger(getClass()).warn("Request rejected {}", e.getClass().getSimpleName());
        String message = e instanceof EmailAlreadyExistsException ? "Email address already exists" :
            e instanceof PatientNotFoundException ? "Patient not found" : "Use a valid ISO date (yyyy-MM-dd)";
        return ResponseEntity.badRequest().body(Map.of("message",message));
    }
}
