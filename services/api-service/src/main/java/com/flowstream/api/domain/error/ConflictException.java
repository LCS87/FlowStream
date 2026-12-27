package com.flowstream.api.domain.error;

/** Violacao de regra de negocio (409), ex.: nome duplicado no tenant. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
