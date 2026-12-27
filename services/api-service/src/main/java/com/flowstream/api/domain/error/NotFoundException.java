package com.flowstream.api.domain.error;

/** Recurso inexistente ou pertencente a outra organizacao (404 por design). */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String entityType, String id) {
        super("%s nao encontrado: %s".formatted(entityType, id));
    }
}
