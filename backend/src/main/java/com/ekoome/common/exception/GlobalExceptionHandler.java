package com.ekoome.common.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidAuthenticationException.class)
    public ProblemDetail handleInvalidAuthentication() {
        return buildProblem(HttpStatus.UNAUTHORIZED, "Authentication failed",
                "Authentication failed", "AUTHENTICATION_FAILED");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied() {
        return buildProblem(HttpStatus.FORBIDDEN, "Access denied",
                "You do not have access to perform this operation", "ACCESS_DENIED");
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFound(
            ResourceNotFoundException ex) {

        return buildProblem(
                HttpStatus.NOT_FOUND,
                "Resource not found",
                ex.getMessage(),
                "RESOURCE_NOT_FOUND"
        );
    }

    @ExceptionHandler(BusinessException.class)
    public ProblemDetail handleBusinessException(
            BusinessException ex) {

        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "Business error",
                ex.getMessage(),
                "BUSINESS_ERROR"
        );
    }

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflictException(
            ConflictException ex) {

        return buildProblem(
                HttpStatus.CONFLICT,
                "Conflict",
                ex.getMessage(),
                "CONFLICT"
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationException(
            MethodArgumentNotValidException ex) {

        Map<String, List<String>> errors = new LinkedHashMap<>();

        ex.getBindingResult().getFieldErrors()
                .forEach(error ->
                    errors.computeIfAbsent(
                        error.getField(),
                        key -> new ArrayList<>()
                    ).add(error.getDefaultMessage())
                );

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Validation failed",
                "One or more fields are invalid",
                "VALIDATION_ERROR"
        );

        problem.setProperty("errors", errors);

        return problem;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleInvalidRequest(
            HttpMessageNotReadableException ex) {

        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "Invalid request",
                "Request body is invalid",
                "INVALID_REQUEST"
        );
    }

    private ProblemDetail buildProblem(
            HttpStatus status,
            String title,
            String detail,
            String code) {

        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(status, detail);

        problem.setTitle(title);
        problem.setProperty("code", code);

        return problem;
    }
}
