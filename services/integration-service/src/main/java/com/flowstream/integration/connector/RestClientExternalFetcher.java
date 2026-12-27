package com.flowstream.integration.connector;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Implementacao RestClient da busca em APIs externas (payload JSON). */
@Component
public class RestClientExternalFetcher implements ExternalFetcher {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public RestClientExternalFetcher(RestClient.Builder restClientBuilder, ObjectMapper objectMapper) {
        this.restClient = restClientBuilder.build();
        this.objectMapper = objectMapper;
    }

    @Override
    public List<Map<String, Object>> fetch(String endpointUrl) {
        String body = restClient.get()
                .uri(endpointUrl)
                .retrieve()
                .body(String.class);
        if (body == null || body.isBlank()) {
            return List.of();
        }
        try {
            Object parsed = objectMapper.readValue(body, Object.class);
            if (parsed instanceof List<?> list) {
                return list.stream()
                        .filter(item -> item instanceof Map<?, ?>)
                        .map(item -> (Map<String, Object>) item)
                        .toList();
            }
            if (parsed instanceof Map<?, ?> map) {
                return List.of((Map<String, Object>) map);
            }
            return List.of();
        } catch (Exception e) {
            throw new IllegalStateException("Payload externo nao e JSON valido", e);
        }
    }
}
