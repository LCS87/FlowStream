package com.flowstream.integration.config;

import com.flowstream.integration.service.ConnectorService;
import com.flowstream.integration.service.IngestionService;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Topicos produzidos por este servico. O broker local vem com
 * auto-create desabilitado, logo a criacao explicita e obrigatoria.
 * Desligavel em ambientes sem broker (testes de contexto H2).
 */
@Configuration
@ConditionalOnProperty(name = "flowstream.topics.auto-create", havingValue = "true", matchIfMissing = true)
public class KafkaTopicsConfig {

    @Bean
    public NewTopic rawEventsTopic() {
        return TopicBuilder.name(IngestionService.TOPIC_RAW).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic alertsTopic() {
        return TopicBuilder.name(ConnectorService.TOPIC_ALERTS).partitions(3).replicas(1).build();
    }
}
