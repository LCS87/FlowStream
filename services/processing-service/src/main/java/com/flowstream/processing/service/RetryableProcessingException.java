package com.flowstream.processing.service;

/** Falha transitória: roteia para retry escalonado (1m → 5m → DLQ). */
public class RetryableProcessingException extends RuntimeException {

    public RetryableProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
