package com.example.wallet;

import com.example.wallet.exception.AccountNotFoundException;
import com.example.wallet.exception.BalanceLimitExceededException;
import com.example.wallet.exception.IdempotencyKeyConflictException;
import com.example.wallet.exception.InvalidTransferException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class WalletService {
    @Autowired
    private WalletAccountRepository accounts;
    @Autowired
    private IdempotencyRecordRepository idempotencyRecords;
    @Autowired
    private TransferTransactionService transferTransactions;

    @Transactional
    public AccountResponse createAccount() {
        WalletAccount account = new WalletAccount(
                UUID.randomUUID().toString(), 0L, "INR", Instant.now());
        return AccountResponse.from(accounts.save(account));
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(String id) {
        WalletAccount account = accounts.findById(id)
                .orElseThrow(() -> new AccountNotFoundException(id));
        return AccountResponse.from(account);
    }

    @Transactional
    public AccountResponse deposit(String id, long amountPaise) {
        requirePositive(amountPaise);
        WalletAccount account = accounts.findByIdForUpdate(id)
                .orElseThrow(() -> new AccountNotFoundException(id));
        if (account.getBalancePaise() > Long.MAX_VALUE - amountPaise) {
            throw new BalanceLimitExceededException(id);
        }

        account.setBalancePaise(account.getBalancePaise() + amountPaise);
        return AccountResponse.from(account);
    }

    public TransferResponse transfer(TransferRequest request) {
        return transfer(request, null);
    }

    public TransferResponse transfer(TransferRequest request, String idempotencyKey) {
        validateIdempotencyKey(idempotencyKey);
        try {
            return transferTransactions.transfer(request, idempotencyKey);
        } catch (DataIntegrityViolationException exception) {
            if (idempotencyKey == null) {
                throw exception;
            }
            IdempotencyRecord committed = idempotencyRecords.findById(idempotencyKey).orElse(null);
            if (committed == null) {
                throw exception;
            }
            return replayOrReject(committed, request, idempotencyKey);
        }
    }

    private TransferResponse replayOrReject(
            IdempotencyRecord previous, TransferRequest request, String idempotencyKey) {
        if (!previous.matches(request)) {
            throw new IdempotencyKeyConflictException(idempotencyKey);
        }
        return previous.toTransferResponse();
    }

    private void validateIdempotencyKey(String key) {
        if (key != null && (key.isBlank() || key.length() > 128)) {
            throw new InvalidTransferException("Idempotency-Key must contain 1 to 128 characters");
        }
    }

    private void requirePositive(long amountPaise) {
        if (amountPaise <= 0) {
            throw new InvalidTransferException("Amount must be greater than zero");
        }
    }
}
