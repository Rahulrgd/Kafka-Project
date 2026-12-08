package com.enduser.tracking;

import com.enduser.event.LocationUpdate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Latest known position per rider. Kafka keeps one rider's events in order inside a partition,
 * but a producer can still send an older reading late (a phone that was offline), so an update
 * only wins if it is newer than what we already have. Replaying the same event is harmless.
 */
@Component
public class LocationStore {

    private final Map<String, LocationUpdate> latestByRider = new ConcurrentHashMap<>();

    /** @return true if the update became the rider's latest position */
    public boolean apply(LocationUpdate update) {
        LocationUpdate result = latestByRider.merge(update.riderId(), update,
                (current, incoming) -> incoming.recordedAt().isAfter(current.recordedAt()) ? incoming : current);
        return result == update;
    }

    public Optional<LocationUpdate> latest(String riderId) {
        return Optional.ofNullable(latestByRider.get(riderId));
    }
}
