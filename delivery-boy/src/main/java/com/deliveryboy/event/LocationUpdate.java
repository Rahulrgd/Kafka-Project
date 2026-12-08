package com.deliveryboy.event;

import java.time.Instant;

/**
 * The event published for every position a rider reports. It is the contract between the
 * two apps: the end-user app reads the same JSON shape.
 */
public record LocationUpdate(String riderId, double latitude, double longitude, Instant recordedAt) {
}
