package com.flowstream.api.domain.error;

/** Operacao permitida apenas a papeis especificos (403 fora do RBAC declarado). */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
