# Wallet Service

A Spring Boot API for accounts and transfers. Amounts and balances are integer paise.

## Requirements

- Java 17+
- Maven 3.6.3+

## Run

    mvn spring-boot:run

The app embeds H2 and stores its database in data/walletdb.mv.db. The database file survives app restarts; no separate database server is needed. H2 is now file-backed rather than purely in-memory so the persistence requirement is met.

## Inspect the tables

Open http://localhost:8080/h2-console while the app is running and connect with:

- JDBC URL: jdbc:h2:file:./data/walletdb
- User: sa
- Password: leave blank

Inspect accounts:

    SELECT id, balance_paise, currency_code, created_at FROM wallet_accounts;

Inspect completed idempotent transfers:

    SELECT idempotency_key, source_account_id, destination_account_id, amount_paise, created_at
    FROM transfer_idempotency;

The JPA entities define wallet_accounts and transfer_idempotency. Spring Data repositories access them. The same entity and repository structure can be kept when changing to a production database; the datasource dependency and connection settings would change.

## API

Create an empty account:

    curl -X POST http://localhost:8080/api/accounts

Deposit 1,250 paise:

    curl -X POST http://localhost:8080/api/accounts/ACCOUNT_ID/deposits -H "Content-Type: application/json" -d '{"amountPaise":1250}'

Read a balance:

    curl http://localhost:8080/api/accounts/ACCOUNT_ID

Transfer 300 paise with an idempotency key:

    curl -X POST http://localhost:8080/api/transfers -H "Content-Type: application/json" -H "Idempotency-Key: transfer-123" -d '{"sourceAccountId":"SOURCE_ID","destinationAccountId":"DESTINATION_ID","amountPaise":300}'

Retrying that request with the same key and same body returns the original transfer response without moving money again. Reusing the key with a different transfer returns 409 Conflict. Keys are stored in the database, so retries still deduplicate after an app restart. If the header is omitted, each request is processed as a new transfer.

Insufficient funds return 409 without changing either account. Invalid amounts return 400; unknown accounts return 404.

## Tests

    mvn test

Tests cover successful and refused transfers, repeated and concurrent retries with the same idempotency key, and simultaneous distinct transfers that conserve the total balance.
