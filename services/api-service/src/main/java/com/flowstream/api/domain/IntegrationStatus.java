package com.flowstream.api.domain;

/** Estados operacionais de uma integracao (monitoramento do ciclo de vida). */
public enum IntegrationStatus {
    ACTIVE,
    DEGRADED,
    PAUSED,
    ERROR
}
