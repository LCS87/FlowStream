package com.flowstream.processing.config;

import com.flowstream.processing.messaging.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/** Topicos consumidos/produzidos por este servico (broker sem auto-create). */
@Configuration
@ConditionalOnProperty(name = "flowstream.topics.auto-create", havingValue = "true", matchIfMissing = true)
public class KafkaTopicsConfig {

    @Bean
    public NewTopic processedEventsTopic() {
        return TopicBuilder.name(Topics.PROCESSED).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic retry1mTopic() {
        return TopicBuilder.name(Topics.RETRY_1M).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic retry5mTopic() {
        return TopicBuilder.name(Topics.RETRY_5M).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic dlqTopic() {
        return TopicBuilder.name(Topics.DLQ).partitions(3).replicas(1).build();
    }
}
