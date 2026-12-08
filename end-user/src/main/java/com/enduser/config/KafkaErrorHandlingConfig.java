package com.enduser.config;

import com.enduser.tracking.InvalidLocationException;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaConnectionDetails;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What happens when a record fails:
 * <ul>
 *   <li>A temporary error (anything else) is retried twice, one second apart.</li>
 *   <li>A record that can never succeed (bad data, or bytes that are not valid JSON) is not
 *       retried at all.</li>
 *   <li>Either way, the record then goes to {@code location-update-topic.DLT} with the error in
 *       its headers, the offset is committed, and the partition moves on. One poison record
 *       never blocks the riders behind it.</li>
 * </ul>
 */
@Configuration
public class KafkaErrorHandlingConfig {

    @Bean
    public DefaultErrorHandler errorHandler(KafkaProperties kafkaProperties, KafkaConnectionDetails connectionDetails) {
        Map<String, Object> producerProps = kafkaProperties.buildProducerProperties(null);
        // Use the same broker address Spring Boot resolved for the listener (env var, or Testcontainers).
        producerProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, connectionDetails.getProducerBootstrapServers());

        // A record that failed to deserialize still holds its raw bytes; one that failed validation
        // holds a LocationUpdate. The recoverer picks the template by the value's type.
        Map<Class<?>, KafkaOperations<?, ?>> templates = new LinkedHashMap<>();
        templates.put(byte[].class, template(producerProps, new ByteArraySerializer()));
        templates.put(Object.class, template(producerProps, jsonSerializer()));

        // Same partition number in the DLT as in the source topic, so one rider's failures stay together.
        var recoverer = new DeadLetterPublishingRecoverer(templates,
                (record, ex) -> new TopicPartition(AppConstants.LOCATION_UPDATE_DLT, record.partition()));

        var handler = new DefaultErrorHandler(recoverer, new FixedBackOff(1000L, 2));
        handler.addNotRetryableExceptions(InvalidLocationException.class);
        return handler;
    }

    private static <V> KafkaTemplate<String, V> template(Map<String, Object> baseProps, Serializer<V> valueSerializer) {
        Map<String, Object> props = new HashMap<>(baseProps);
        props.remove(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG);
        props.remove(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG);
        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(props, new StringSerializer(), valueSerializer));
    }

    private static JsonSerializer<Object> jsonSerializer() {
        JsonSerializer<Object> serializer = new JsonSerializer<>();
        serializer.setAddTypeInfo(false);
        return serializer;
    }
}
