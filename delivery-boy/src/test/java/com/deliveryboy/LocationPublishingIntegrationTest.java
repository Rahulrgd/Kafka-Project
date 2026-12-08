package com.deliveryboy;

import com.deliveryboy.event.LocationUpdate;
import com.deliveryboy.service.KafkaService;
import com.deliveryboy.web.PublishResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Publishes to a real Kafka broker in Docker. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
class LocationPublishingIntegrationTest {

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    @Autowired
    private KafkaService kafkaService;

    @Test
    void everyUpdateOfOneRiderLandsOnTheSamePartitionInOrder() throws Exception {
        List<PublishResult> results = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            LocationUpdate update = new LocationUpdate("rider-42", 18.52 + i * 0.001, 73.85, Instant.now());
            results.add(kafkaService.publish(update).get(10, TimeUnit.SECONDS));
        }

        assertThat(results).extracting(PublishResult::partition).containsOnly(results.get(0).partition());
        assertThat(results).extracting(PublishResult::offset).isSorted();
    }

    @Test
    void ridersAreSpreadOverThePartitions() throws Exception {
        List<Integer> partitions = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            LocationUpdate update = new LocationUpdate("rider-" + i, 18.52, 73.85, Instant.now());
            partitions.add(kafkaService.publish(update).get(10, TimeUnit.SECONDS).partition());
        }

        assertThat(partitions).containsOnly(0, 1, 2).contains(0, 1, 2);
    }
}
