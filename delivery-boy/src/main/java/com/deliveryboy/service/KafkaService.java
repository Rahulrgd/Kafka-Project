package com.deliveryboy.service;

import com.deliveryboy.config.AppConstants;
import com.deliveryboy.event.LocationUpdate;
import com.deliveryboy.web.PublishResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
public class KafkaService {

    private static final Logger logger = LoggerFactory.getLogger(KafkaService.class);

    private final KafkaTemplate<String, LocationUpdate> kafkaTemplate;

    public KafkaService(KafkaTemplate<String, LocationUpdate> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Publishes the update with the rider id as the record key. Kafka hashes the key to pick
     * the partition, so every update of one rider goes to the same partition, in order.
     */
    public CompletableFuture<PublishResult> publish(LocationUpdate update) {
        return kafkaTemplate.send(AppConstants.LOCATION_TOPIC_NAME, update.riderId(), update)
                .thenApply(result -> toPublishResult(update, result))
                .whenComplete((published, error) -> {
                    if (error != null) {
                        logger.error("Could not publish location of rider {}", update.riderId(), error);
                    } else {
                        logger.info("Published rider {} to partition {} at offset {}",
                                published.riderId(), published.partition(), published.offset());
                    }
                });
    }

    private static PublishResult toPublishResult(LocationUpdate update, SendResult<String, LocationUpdate> result) {
        var metadata = result.getRecordMetadata();
        return new PublishResult(update.riderId(), metadata.partition(), metadata.offset());
    }
}
