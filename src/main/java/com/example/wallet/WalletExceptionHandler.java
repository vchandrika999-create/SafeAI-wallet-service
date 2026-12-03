package com.example.wallet;

import com.example.wallet.exception.AccountNotFoundException;
import com.example.wallet.exception.BalanceLimitExceededException;
import com.example.wallet.exception.IdempotencyKeyConflictException;
import com.example.wallet.exception.InsufficientFundsException;
import com.example.wallet.exception.InvalidTransferException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class WalletExceptionHandler {
    @ExceptionHandler(AccountNotFoundException.class)
    ResponseEntity<ApiError> notFound(AccountNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiError("ACCOUNT_NOT_FOUND", ex.getMessage()));
    }

    @ExceptionHandler(InsufficientFundsException.class)
    ResponseEntity<ApiError> insufficient(InsufficientFundsException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("INSUFFICIENT_FUNDS", ex.getMessage()));
    }

    @ExceptionHandler(BalanceLimitExceededException.class)
    ResponseEntity<ApiError> limit(BalanceLimitExceededException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("BALANCE_LIMIT_EXCEEDED", ex.getMessage()));
    }

    @ExceptionHandler(IdempotencyKeyConflictException.class)
    ResponseEntity<ApiError> idempotencyConflict(IdempotencyKeyConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError("IDEMPOTENCY_KEY_CONFLICT", ex.getMessage()));
    }

    @ExceptionHandler(InvalidTransferException.class)
    ResponseEntity<ApiError> invalid(InvalidTransferException ex) {
        return ResponseEntity.badRequest().body(new ApiError("INVALID_REQUEST", ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream().findFirst()
                .map(error -> error.getField() + " " + error.getDefaultMessage()).orElse("Invalid request");
        return ResponseEntity.badRequest().body(new ApiError("INVALID_REQUEST", message));
    }
}
