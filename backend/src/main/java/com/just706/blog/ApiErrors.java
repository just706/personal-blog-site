package com.just706.blog;

import java.util.Map;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CsrfController {
    @GetMapping("/api/csrf") CsrfToken csrf(CsrfToken token) { return token; }
}
@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String,String>> status(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("error", e.getReason() == null ? "not_found" : e.getReason()));
    }
    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class})
    ResponseEntity<Map<String,String>> invalid() { return ResponseEntity.badRequest().body(Map.of("error","invalid_input")); }
    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    ResponseEntity<Map<String,String>> conflict() { return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error","conflict")); }
    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<Map<String,String>> database() { return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error","database_unavailable")); }
}
