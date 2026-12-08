package com.enduser.event;

import java.time.Instant;

/** Same JSON shape the delivery-boy app publishes. */
public record LocationUpdate(String riderId, double latitude, double longitude, Instant recordedAt) {
}
