# Kafka Project with Spring Boot: live rider location tracking

Two Spring Boot apps that talk only through Kafka, modelled on a food-delivery app:

- **`delivery-boy`** (producer): riders report their position over REST; each position is published as a JSON
  event, keyed by rider id.
- **`end-user`** (consumer): keeps the latest position of every rider and serves it to customers over REST.

```
POST /location/update ──► delivery-boy ──► location-update-topic (3 partitions, key = riderId)
                                                     │
                               end-user (group-1, 3 consumer threads)
                                 ├─► latest position per rider ──► GET /riders/{riderId}/location
                                 └─► bad records ──► location-update-topic.DLT
```

## What it shows

| Kafka concept | Where |
|---|---|
| **Keys and ordering**: every update of one rider has the same key, so it goes to the same partition and is read in order | `KafkaService.publish` |
| **Partitions and consumer groups**: 3 partitions, 3 listener threads; a second `end-user` instance joins the group and Kafka rebalances (at most 3 consumers get work: the partition count is the ceiling) | `KafkaConfig`, `LocationListener` |
| **Durable, duplicate-free producing**: `acks=all` + idempotent producer; the API answers after the broker stores the event, with its partition and offset | `delivery-boy/application.properties` |
| **JSON events between services** without sharing Java classes (no type headers) | both `application.properties` |
| **Out-of-order safety**: an older position never overwrites a newer one; replaying an event is harmless | `LocationStore` |
| **Retries and a dead-letter topic**: temporary errors are retried twice; invalid data and unreadable bytes go straight to `location-update-topic.DLT` with the error in the headers, so one bad record never blocks a partition | `KafkaErrorHandlingConfig` |
| **Integration tests on a real broker** with Testcontainers | `src/test` in both apps |

## Run it

Requirements: Java 21, Maven, Docker.

```bash
docker compose up -d                                   # Kafka 3.8 in KRaft mode on localhost:9092

cd delivery-boy && mvn spring-boot:run                 # port 8080
cd end-user && mvn spring-boot:run                     # port 8081 (second terminal)

curl -X POST localhost:8080/location/update \
     -H 'Content-Type: application/json' \
     -d '{"riderId":"rider-7","latitude":18.5204,"longitude":73.8567}'
# {"riderId":"rider-7","partition":0,"offset":0}

curl localhost:8081/riders/rider-7/location
# {"riderId":"rider-7","latitude":18.5204,"longitude":73.8567,"recordedAt":"..."}
```

Scale the consumer: start a second `end-user` with `SERVER_PORT=8082 mvn spring-boot:run`, then
`docker exec kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group group-1`
shows the rebalanced group: six consumers, three of them with a partition each, the rest on standby.

Send a poison pill and find it in the dead-letter topic:

```bash
echo 'rider-7:not json' | docker exec -i kafka /opt/kafka/bin/kafka-console-producer.sh \
  --bootstrap-server localhost:9092 --topic location-update-topic --property parse.key=true --property key.separator=:
docker exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic location-update-topic.DLT --from-beginning --property print.headers=true
```

## Tests

`mvn test` in each app starts a real Kafka broker in Docker (Testcontainers):

- `delivery-boy`: one rider's updates always land on one partition with increasing offsets; many riders spread
  over all three partitions.
- `end-user`: the newest position wins over a late, older one; an out-of-range position and a non-JSON record
  both end up in the dead-letter topic, and the rider's next valid update is still processed.

## What a production version would add

- A schema registry (Avro or Protobuf) instead of two copies of the event class, so producer and consumer can
  evolve the event safely.
- A shared store (Redis or a database) instead of the in-memory map, so all consumer instances answer the same.
- 3 brokers with `replication.factor=3` and `min.insync.replicas=2`.
- Metrics on consumer lag and on the dead-letter topic.

## License

MIT, see [LICENSE](LICENSE).
