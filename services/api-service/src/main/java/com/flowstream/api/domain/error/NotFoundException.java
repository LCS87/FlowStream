package com.flowstream.api.domain.error;

public class NotFoundException extends RuntimeException {

    public NotFoundException(String entityType, String id) {
        super("%s nao encontrado: %s".formatted(entityType, id));
    }
}
