package com.flowstream.processing.messaging;

/** Topicos do contrato FlowStream consumidos/produzidos pelo processing. */
public final class Topics {

    private Topics() {
    }

    public static final String RAW = "flowstream.events.raw";
    public static final String PROCESSED = "flowstream.events.processed";
    public static final String RETRY_1M = "flowstream.events.retry.1m";
    public static final String RETRY_5M = "flowstream.events.retry.5m";
    public static final String DLQ = "flowstream.events.dlq";
}
