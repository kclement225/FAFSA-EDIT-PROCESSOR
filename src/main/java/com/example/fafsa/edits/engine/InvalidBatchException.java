package com.example.fafsa.edits.engine;

/** The batch request itself is unacceptable (empty, too big, contains null). Mapped to HTTP 400. */
public class InvalidBatchException extends RuntimeException {

    public InvalidBatchException(String message) {
        super(message);
    }
}
