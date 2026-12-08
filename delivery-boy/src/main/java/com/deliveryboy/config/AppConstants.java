package com.deliveryboy.config;

public final class AppConstants {

    public static final String LOCATION_TOPIC_NAME = "location-update-topic";

    // One partition per consumer thread on the end-user side. All updates of one rider
    // share a key, so they always land on the same partition and stay in order.
    public static final int LOCATION_TOPIC_PARTITIONS = 3;

    private AppConstants() {
    }
}
