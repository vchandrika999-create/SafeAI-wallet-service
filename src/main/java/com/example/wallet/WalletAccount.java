package com.example.wallet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "wallet_accounts")
public class WalletAccount {
    @Id
    @Column(nullable = false, length = 36)
    private String id;

    @Column(name = "balance_paise", nullable = false)
    private long balancePaise;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected WalletAccount() {
    }

    public WalletAccount(String id, long balancePaise, String currencyCode, Instant createdAt) {
        this.id = id;
        this.balancePaise = balancePaise;
        this.currencyCode = currencyCode;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public long getBalancePaise() {
        return balancePaise;
    }

    public void setBalancePaise(long balancePaise) {
        this.balancePaise = balancePaise;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
