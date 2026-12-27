package com.flowstream.integration.connector;

import java.util.List;
import java.util.Map;

/** Abstracao do acesso a API externa (facilita testes do circuit breaker). */
public interface ExternalFetcher {

    /** Busca objetos de negocio da fonte externa; lanca excecao em falha. */
    List<Map<String, Object>> fetch(String endpointUrl);
}
