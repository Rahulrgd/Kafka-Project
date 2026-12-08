package com.enduser.tracking;

/** A record that can never be processed: retrying it would fail the same way every time. */
public class InvalidLocationException extends RuntimeException {

    public InvalidLocationException(String message) {
        super(message);
    }
}
