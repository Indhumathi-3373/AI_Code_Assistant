package com.codementor.exception;

import org.springframework.http.HttpStatus;

public class AiServiceException extends ApiException {
    public AiServiceException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public AiServiceException(HttpStatus status, String code, String message, Throwable cause) {
        super(status, code, message, cause);
    }
}
