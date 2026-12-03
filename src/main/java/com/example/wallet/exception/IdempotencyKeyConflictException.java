package com.example.wallet.exception;

public class IdempotencyKeyConflictException extends RuntimeException {
    public IdempotencyKeyConflictException(String key) {
        super("Idempotency-Key was already used for a different transfer: " + key);
    }
}
