package com.enduser.web;

import com.enduser.event.LocationUpdate;
import com.enduser.tracking.LocationStore;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RiderLocationController {

    private final LocationStore store;

    public RiderLocationController(LocationStore store) {
        this.store = store;
    }

    /** What the customer's app would poll: where is my rider now? */
    @GetMapping("/riders/{riderId}/location")
    public ResponseEntity<LocationUpdate> latest(@PathVariable String riderId) {
        return ResponseEntity.of(store.latest(riderId));
    }
}
