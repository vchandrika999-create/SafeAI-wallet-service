package com.example.wallet;

import com.example.wallet.exception.AccountNotFoundException;
import com.example.wallet.exception.BalanceLimitExceededException;
import com.example.wallet.exception.IdempotencyKeyConflictException;
import com.example.wallet.exception.InsufficientFundsException;
import com.example.wallet.exception.InvalidTransferException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class TransferTransactionService {
    @Autowired
    private WalletAccountRepository accounts;
    @Autowired
    private IdempotencyRecordRepository idempotencyRecords;

    @Transactional
    public TransferResponse transfer(TransferRequest request, String idempotencyKey) {
        long amount = request.amountPaise();
        requirePositive(amount);
        String sourceId = request.sourceAccountId();
        String destinationId = request.destinationAccountId();
        if (sourceId.equals(destinationId)) {
            throw new InvalidTransferException("Accounts must be different");
        }

        if (idempotencyKey != null) {
            IdempotencyRecord previous = idempotencyRecords.findById(idempotencyKey).orElse(null);
            if (previous != null) {
                return replayOrReject(previous, request, idempotencyKey);
            }
        }

        String firstId = sourceId.compareTo(destinationId) < 0 ? sourceId : destinationId;
        String secondId = sourceId.compareTo(destinationId) < 0 ? destinationId : sourceId;
        WalletAccount first = findForUpdate(firstId);
        WalletAccount second = findForUpdate(secondId);
        WalletAccount source = firstId.equals(sourceId) ? first : second;
        WalletAccount destination = firstId.equals(destinationId) ? first : second;

        if (source.getBalancePaise() < amount) {
            throw new InsufficientFundsException(sourceId);
        }
        if (destination.getBalancePaise() > Long.MAX_VALUE - amount) {
            throw new BalanceLimitExceededException(destinationId);
        }

        source.setBalancePaise(source.getBalancePaise() - amount);
        destination.setBalancePaise(destination.getBalancePaise() + amount);
        TransferResponse response = new TransferResponse(sourceId, destinationId, amount);

        if (idempotencyKey != null) {
            idempotencyRecords.saveAndFlush(new IdempotencyRecord(
                    idempotencyKey, sourceId, destinationId, amount, Instant.now()));
        }
        return response;
    }

    private TransferResponse replayOrReject(
            IdempotencyRecord previous, TransferRequest request, String idempotencyKey) {
        if (!previous.matches(request)) {
            throw new IdempotencyKeyConflictException(idempotencyKey);
        }
        return previous.toTransferResponse();
    }

    private WalletAccount findForUpdate(String id) {
        return accounts.findByIdForUpdate(id)
                .orElseThrow(() -> new AccountNotFoundException(id));
    }

    private void requirePositive(long amountPaise) {
        if (amountPaise <= 0) {
            throw new InvalidTransferException("Amount must be greater than zero");
        }
    }
}
