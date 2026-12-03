package com.example.wallet;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record DepositRequest(@NotNull @Positive Long amountPaise) {
}
