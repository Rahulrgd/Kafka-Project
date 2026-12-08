package com.enduser;

import com.enduser.config.AppConstants;
import com.enduser.tracking.LocationStore;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Runs the consumer against a real Kafka broker in Docker. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
class LocationTrackingIntegrationTest {

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    private static KafkaProducer<String, String> producer;

    @Autowired
    private LocationStore store;

    @BeforeAll
    static void startProducer() {
        producer = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class));
    }

    @AfterAll
    static void stopProducer() {
        producer.close();
    }

    @Test
    void latestPositionWinsAndAnOlderUpdateIsIgnored() {
        String rider = rider();
        send(rider, json(rider, 18.52, 73.85, "2026-12-08T10:00:05Z"));
        send(rider, json(rider, 18.50, 73.80, "2026-12-08T10:00:01Z")); // arrives late, older

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(store.latest(rider)).hasValueSatisfying(update -> {
                    assertThat(update.latitude()).isEqualTo(18.52);
                    assertThat(update.longitude()).isEqualTo(73.85);
                }));
    }

    @Test
    void invalidAndUnreadableRecordsGoToTheDeadLetterTopicWithoutBlockingTheRider() {
        String rider = rider();
        send(rider, json(rider, 95.0, 73.85, "2026-12-08T10:00:00Z")); // latitude out of range
        send(rider, "this is not json");                               // poison pill
        send(rider, json(rider, 18.52, 73.85, "2026-12-08T10:00:10Z")); // still processed after both

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(store.latest(rider)).hasValueSatisfying(update ->
                        assertThat(update.latitude()).isEqualTo(18.52)));

        List<ConsumerRecord<String, String>> deadLetters = readDeadLetters(rider, 2);
        assertThat(deadLetters).extracting(ConsumerRecord::value)
                .anySatisfy(value -> assertThat(value).contains("95.0"))
                .anySatisfy(value -> assertThat(value).isEqualTo("this is not json"));
        assertThat(deadLetters).allSatisfy(record ->
                assertThat(header(record, "kafka_dlt-exception-message")).isNotBlank());
    }

    private static List<ConsumerRecord<String, String>> readDeadLetters(String rider, int expected) {
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "dlt-reader-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(AppConstants.LOCATION_UPDATE_DLT));
            List<ConsumerRecord<String, String>> found = new ArrayList<>();
            await().atMost(Duration.ofSeconds(20)).until(() -> {
                consumer.poll(Duration.ofMillis(500)).forEach(record -> {
                    if (rider.equals(record.key())) {
                        found.add(record);
                    }
                });
                return found.size() >= expected;
            });
            return found;
        }
    }

    private static String header(ConsumerRecord<?, ?> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }

    private static void send(String key, String value) {
        producer.send(new ProducerRecord<>(AppConstants.LOCATION_UPDATE_TOPIC, key, value));
        producer.flush();
    }

    private static String json(String rider, double lat, double lng, String recordedAt) {
        return """
                {"riderId":"%s","latitude":%s,"longitude":%s,"recordedAt":"%s"}""".formatted(rider, lat, lng, recordedAt);
    }

    private static String rider() {
        return "rider-" + UUID.randomUUID();
    }
}
