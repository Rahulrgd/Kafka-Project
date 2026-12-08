package com.deliveryboy.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    public NewTopic locationTopic() {
        return TopicBuilder.name(AppConstants.LOCATION_TOPIC_NAME)
                .partitions(AppConstants.LOCATION_TOPIC_PARTITIONS)
                .replicas(1) // single broker in docker-compose; use 3 on a real cluster
                .build();
    }
}
