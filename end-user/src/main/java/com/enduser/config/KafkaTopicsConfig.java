package com.enduser.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicsConfig {

    // Declared here too (same settings as delivery-boy), so either app can start first.
    @Bean
    public NewTopic locationTopic() {
        return TopicBuilder.name(AppConstants.LOCATION_UPDATE_TOPIC).partitions(3).replicas(1).build();
    }

    // The dead-letter topic mirrors the source topic's 3 partitions.
    @Bean
    public NewTopic locationDeadLetterTopic() {
        return TopicBuilder.name(AppConstants.LOCATION_UPDATE_DLT).partitions(3).replicas(1).build();
    }
}
