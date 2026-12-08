package com.deliveryboy.web;

/** Where the broker stored the event: useful to see that one rider always maps to one partition. */
public record PublishResult(String riderId, int partition, long offset) {
}
