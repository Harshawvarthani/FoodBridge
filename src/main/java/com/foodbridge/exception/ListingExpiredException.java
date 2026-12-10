package com.foodbridge.exception;

public class ListingExpiredException extends ConflictException {
    public ListingExpiredException(String message) {
        super(message);
    }
}

