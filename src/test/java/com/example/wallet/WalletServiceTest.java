package com.example.wallet;

import com.example.wallet.exception.IdempotencyKeyConflictException;
import com.example.wallet.exception.InsufficientFundsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:wallet_test;DB_CLOSE_DELAY=-1",
                "spring.jpa.hibernate.ddl-auto=create-drop"
        })
class WalletServiceTest {
    @Autowired
    private WalletService wallet;
    @Autowired
    private WalletAccountRepository accounts;
    @Autowired
    private IdempotencyRecordRepository idempotencyRecords;

    @BeforeEach
    void clearTables() {
        idempotencyRecords.deleteAll();
        accounts.deleteAll();
    }

    @Test
    void transfersPaiseBetweenAccounts() {
        AccountResponse source = wallet.createAccount();
        AccountResponse destination = wallet.createAccount();
        wallet.deposit(source.id(), 1_000L);

        TransferResponse result = wallet.transfer(
                new TransferRequest(source.id(), destination.id(), 300L));

        assertEquals(source.id(), result.sourceAccountId());
        assertEquals(destination.id(), result.destinationAccountId());
        assertEquals(300L, result.amountPaise());
        assertEquals(700L, wallet.getAccount(source.id()).balancePaise());
        assertEquals(300L, wallet.getAccount(destination.id()).balancePaise());
    }

    @Test
    void refusesTransferWhenSourceHasInsufficientFunds() {
        AccountResponse source = wallet.createAccount();
        AccountResponse destination = wallet.createAccount();
        wallet.deposit(source.id(), 500L);

        assertThrows(InsufficientFundsException.class,
                () -> wallet.transfer(new TransferRequest(source.id(), destination.id(), 600L)));

        assertEquals(500L, wallet.getAccount(source.id()).balancePaise());
        assertEquals(0L, wallet.getAccount(destination.id()).balancePaise());
    }

    @Test
    void repeatedIdempotencyKeyReplaysTheOriginalTransfer() {
        AccountResponse source = wallet.createAccount();
        AccountResponse destination = wallet.createAccount();
        wallet.deposit(source.id(), 1_000L);
        TransferRequest request = new TransferRequest(source.id(), destination.id(), 300L);

        TransferResponse first = wallet.transfer(request, "deposit-then-transfer-1");
        TransferResponse retry = wallet.transfer(request, "deposit-then-transfer-1");

        assertEquals(first, retry);
        assertEquals(700L, wallet.getAccount(source.id()).balancePaise());
        assertEquals(300L, wallet.getAccount(destination.id()).balancePaise());
        assertEquals(1L, idempotencyRecords.count());

        assertThrows(IdempotencyKeyConflictException.class,
                () -> wallet.transfer(new TransferRequest(source.id(), destination.id(), 200L),
                        "deposit-then-transfer-1"));
        assertEquals(700L, wallet.getAccount(source.id()).balancePaise());
        assertEquals(300L, wallet.getAccount(destination.id()).balancePaise());
    }

    @Test
    void simultaneousRetriesWithTheSameKeyTransferOnlyOnce() throws Exception {
        AccountResponse source = wallet.createAccount();
        AccountResponse destination = wallet.createAccount();
        wallet.deposit(source.id(), 1_000L);
        TransferRequest request = new TransferRequest(source.id(), destination.id(), 300L);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<TransferResponse>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < 2; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timed out waiting to start");
                    }
                    return wallet.transfer(request, "same-request-key");
                }));
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            TransferResponse first = futures.get(0).get(30, TimeUnit.SECONDS);
            TransferResponse second = futures.get(1).get(30, TimeUnit.SECONDS);
            assertEquals(first, second);
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        }

        assertEquals(700L, wallet.getAccount(source.id()).balancePaise());
        assertEquals(300L, wallet.getAccount(destination.id()).balancePaise());
        assertEquals(1L, idempotencyRecords.count());
    }

    @Test
    void simultaneousTransfersConserveTheTotalBalance() throws Exception {
        AccountResponse first = wallet.createAccount();
        AccountResponse second = wallet.createAccount();
        wallet.deposit(first.id(), 10_000L);
        wallet.deposit(second.id(), 10_000L);

        int threadCount = 8;
        int transfersPerThread = 250;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {
                boolean forward = i % 2 == 0;
                String source = forward ? first.id() : second.id();
                String destination = forward ? second.id() : first.id();
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timed out waiting to start");
                    }
                    for (int transfer = 0; transfer < transfersPerThread; transfer++) {
                        wallet.transfer(new TransferRequest(source, destination, 1L));
                    }
                    return null;
                }));
            }

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        }

        long firstBalance = wallet.getAccount(first.id()).balancePaise();
        long secondBalance = wallet.getAccount(second.id()).balancePaise();
        assertTrue(firstBalance >= 0);
        assertTrue(secondBalance >= 0);
        assertEquals(20_000L, firstBalance + secondBalance);
    }
}
