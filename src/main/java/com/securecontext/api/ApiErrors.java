package com.securecontext.api;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Void> unauthorized() {
        return ResponseEntity.status(401).build();
    }

    @ExceptionHandler({com.securecontext.chat.Safety.InvalidQuestion.class,
            MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    ResponseEntity<Void> invalid() {
        return ResponseEntity.badRequest().build();
    }

    @ExceptionHandler(com.securecontext.data.RequestQuota.LimitReached.class)
    ResponseEntity<Void> limited() {
        return ResponseEntity.status(429).header("Retry-After", "60").build();
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Void> failed() {
        return ResponseEntity.status(503).build();
    }
}
