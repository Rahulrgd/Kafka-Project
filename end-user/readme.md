# end-user (consumer)

Consumes `location-update-topic` and serves the latest position of each rider.

- `GET /riders/{riderId}/location` returns the newest known position, or 404.
- `LocationListener` runs 3 consumer threads in group `group-1`, one per partition. A second instance joins the
  group and Kafka rebalances; with 3 partitions, at most 3 consumers in the group get work.
- `LocationStore` keeps a position only if it is newer than the stored one, so a late event or a replay never
  moves a rider backwards.
- Errors (`KafkaErrorHandlingConfig`):
  - invalid data (`InvalidLocationException`) and records that are not valid JSON (`ErrorHandlingDeserializer`)
    are **not retried** and go straight to `location-update-topic.DLT`;
  - any other error is retried twice, one second apart, then sent to the DLT;
  - DLT records keep the original key and bytes, plus headers with the exception, topic, partition and offset.

Broker address: `KAFKA_BOOTSTRAP_SERVERS` (default `localhost:9092`). See the [main readme](../readme.md) to run
everything.
