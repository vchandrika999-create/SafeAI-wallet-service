package com.example.wallet.exception;

public class BalanceLimitExceededException extends RuntimeException {
    public BalanceLimitExceededException(String id) {
        super("Balance limit exceeded for account: " + id);
    }
}
