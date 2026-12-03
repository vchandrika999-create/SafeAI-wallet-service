package com.example.wallet;

public record TransferResponse(String sourceAccountId, String destinationAccountId, long amountPaise) {
}
