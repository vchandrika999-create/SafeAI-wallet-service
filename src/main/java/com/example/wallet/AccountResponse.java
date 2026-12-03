package com.example.wallet;

import java.time.Instant;

public record AccountResponse(String id, long balancePaise, String currencyCode, Instant createdAt) {
    static AccountResponse from(WalletAccount account) {
        return new AccountResponse(
                account.getId(),
                account.getBalancePaise(),
                account.getCurrencyCode(),
                account.getCreatedAt());
    }
}
