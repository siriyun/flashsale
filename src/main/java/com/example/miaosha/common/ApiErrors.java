package com.example.miaosha.common;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class ApiErrors {
  @ExceptionHandler(BusinessException.class)
  ResponseEntity<?> business(BusinessException e) {
    var status =
        switch (e.getMessage()) {
          case "LOGIN_REQUIRED", "TOKEN_EXPIRED" -> HttpStatus.UNAUTHORIZED;
          case "MERCHANT_REQUIRED" -> HttpStatus.FORBIDDEN;
          case "NOT_FOUND", "MERCHANT_MISSING" -> HttpStatus.NOT_FOUND;
          default -> HttpStatus.CONFLICT;
        };
    return ResponseEntity.status(status).body(Map.of("error", e.getMessage()));
  }

  @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class})
  ResponseEntity<?> invalid() {
    return ResponseEntity.badRequest().body(Map.of("error", "INVALID_ARGUMENT"));
  }
}
