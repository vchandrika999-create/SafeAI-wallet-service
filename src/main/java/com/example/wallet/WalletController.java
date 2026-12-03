package com.example.wallet;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class WalletController {
    private final WalletService wallet;
    public WalletController(WalletService wallet) { this.wallet = wallet; }

    @PostMapping("/accounts")
    public ResponseEntity<AccountResponse> createAccount() {
        return ResponseEntity.status(HttpStatus.CREATED).body(wallet.createAccount());
    }

    @GetMapping("/accounts/{id}")
    public AccountResponse getAccount(@PathVariable String id) { return wallet.getAccount(id); }

    @PostMapping("/accounts/{id}/deposits")
    public AccountResponse deposit(@PathVariable String id, @Valid @RequestBody DepositRequest request) {
        return wallet.deposit(id, request.amountPaise());
    }

    @PostMapping("/transfers")
    public TransferResponse transfer(
            @Valid @RequestBody TransferRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return wallet.transfer(request, idempotencyKey);
    }
}
