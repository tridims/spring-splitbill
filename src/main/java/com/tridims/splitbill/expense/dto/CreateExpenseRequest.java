package com.tridims.splitbill.expense.dto;

import com.tridims.splitbill.expense.SplitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CreateExpenseRequest(
        @NotBlank String description,
        @NotNull BigDecimal amount,
        @NotNull UUID paidBy,
        @NotNull SplitType splitType,
        @Valid List<SplitEntryRequest> splits
) {

    public record SplitEntryRequest(
            @NotNull UUID participantId,
            BigDecimal amount,
            BigDecimal percentage
    ) {
    }
}
