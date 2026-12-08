# delivery-boy (producer)

Accepts a rider's position over REST and publishes it to `location-update-topic`.

- `POST /location/update` with `{"riderId": "...", "latitude": ..., "longitude": ...}`; coordinates are validated
  (400 if out of range).
- The event (`LocationUpdate`: rider id, latitude, longitude, `recordedAt`) is sent as JSON with the **rider id as
  the key**, so all updates of one rider go to the same partition.
- The topic is created on startup with 3 partitions (`KafkaConfig`).
- `acks=all` and the idempotent producer: the response (`202`, with partition and offset) is sent only after the
  broker has stored the event, and a retried send cannot create a duplicate.

Broker address: `KAFKA_BOOTSTRAP_SERVERS` (default `localhost:9092`). See the [main readme](../readme.md) to run
everything.
