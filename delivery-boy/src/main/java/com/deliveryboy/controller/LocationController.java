package com.deliveryboy.controller;

import com.deliveryboy.event.LocationUpdate;
import com.deliveryboy.service.KafkaService;
import com.deliveryboy.web.LocationRequest;
import com.deliveryboy.web.PublishResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/location")
public class LocationController {

    private final KafkaService kafkaService;
    private final Clock clock;

    public LocationController(KafkaService kafkaService, Clock clock) {
        this.kafkaService = kafkaService;
        this.clock = clock;
    }

    /**
     * Accepts a rider's position and answers once the broker has stored it (acks=all), with
     * the partition and offset it was written to. Returning the future keeps the request
     * thread free while Kafka acknowledges.
     */
    @PostMapping("/update")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CompletableFuture<PublishResult> updateLocation(@Valid @RequestBody LocationRequest request) {
        LocationUpdate update = new LocationUpdate(
                request.riderId(), request.latitude(), request.longitude(), Instant.now(clock));
        return kafkaService.publish(update);
    }
}
