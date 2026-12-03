package com.example.wallet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;

@Entity
@Table(name = "transfer_idempotency")
public class IdempotencyRecord implements Persistable<String> {
    @Id
    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "source_account_id", nullable = false, length = 36)
    private String sourceAccountId;

    @Column(name = "destination_account_id", nullable = false, length = 36)
    private String destinationAccountId;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Transient
    private boolean newRecord = true;

    protected IdempotencyRecord() {
    }

    public IdempotencyRecord(String key, String sourceId, String destinationId, long amountPaise, Instant createdAt) {
        this.idempotencyKey = key;
        this.sourceAccountId = sourceId;
        this.destinationAccountId = destinationId;
        this.amountPaise = amountPaise;
        this.createdAt = createdAt;
    }

    @Override
    public String getId() {
        return idempotencyKey;
    }

    @Override
    public boolean isNew() {
        return newRecord;
    }

    @PrePersist
    @PostLoad
    private void markNotNew() {
        newRecord = false;
    }

    public boolean matches(TransferRequest request) {
        return sourceAccountId.equals(request.sourceAccountId())
                && destinationAccountId.equals(request.destinationAccountId())
                && amountPaise == request.amountPaise();
    }

    public TransferResponse toTransferResponse() {
        return new TransferResponse(sourceAccountId, destinationAccountId, amountPaise);
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }
}
