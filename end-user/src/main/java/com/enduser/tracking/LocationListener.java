package com.enduser.tracking;

import com.enduser.config.AppConstants;
import com.enduser.event.LocationUpdate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class LocationListener {

    private static final Logger logger = LoggerFactory.getLogger(LocationListener.class);

    private final LocationStore store;

    public LocationListener(LocationStore store) {
        this.store = store;
    }

    // concurrency = 3: one consumer thread per partition. Add a second instance of this app with
    // the same group id and Kafka rebalances the partitions between them.
    @KafkaListener(topics = AppConstants.LOCATION_UPDATE_TOPIC, groupId = AppConstants.GROUP_ID, concurrency = "3")
    public void onLocationUpdate(@Payload LocationUpdate update,
                                 @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
                                 @Header(KafkaHeaders.OFFSET) long offset) {
        validate(update);
        boolean applied = store.apply(update);
        logger.info("Rider {} at ({}, {}) from partition {} offset {}{}", update.riderId(),
                update.latitude(), update.longitude(), partition, offset, applied ? "" : " (older, ignored)");
    }

    private static void validate(LocationUpdate update) {
        if (update.riderId() == null || update.riderId().isBlank()) {
            throw new InvalidLocationException("Location update without a rider id");
        }
        if (update.recordedAt() == null) {
            throw new InvalidLocationException("Location update of rider " + update.riderId() + " has no timestamp");
        }
        if (Math.abs(update.latitude()) > 90 || Math.abs(update.longitude()) > 180) {
            throw new InvalidLocationException("Coordinates out of range for rider " + update.riderId());
        }
    }
}
