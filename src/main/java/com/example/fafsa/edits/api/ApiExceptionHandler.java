package com.example.fafsa.edits.api;

import com.example.fafsa.edits.engine.InvalidBatchException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /** Unparseable JSON, wrong types, bad dates or unknown enum values. Details are not echoed (PII). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail unreadable(HttpMessageNotReadableException e) {
        log.warn("Rejected unreadable request body: {}", e.getMostSpecificCause().getClass().getSimpleName());
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Request body is missing or malformed. Check JSON syntax, date format (YYYY-MM-DD), "
                        + "numeric fields, and that dependencyStatus is DEPENDENT/INDEPENDENT and "
                        + "maritalStatus is SINGLE/MARRIED.");
        p.setTitle("Malformed request");
        return p;
    }

    @ExceptionHandler(InvalidBatchException.class)
    public ProblemDetail invalidBatch(InvalidBatchException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        p.setTitle("Invalid batch");
        return p;
    }
}
