package com.tridims.splitbill.expense.dto;

import com.tridims.splitbill.expense.SplitType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CreateExpenseRequest(
        @Schema(description = "Expense description", example = "Dinner")
        @NotBlank String description,
        @Schema(description = "Total expense amount", example = "100.00")
        @NotNull BigDecimal amount,
        @Schema(description = "UUID of the participant who paid", example = "00000000-0000-0000-0000-000000000001")
        @NotNull UUID paidBy,
        @Schema(description = "Split rule: EQUAL divides the amount evenly, EXACT uses the given amounts, PERCENTAGE uses the given percentages.", example = "EQUAL")
        @NotNull SplitType splitType,
        @Schema(description = "Optional. EQUAL: split across all group participants when omitted, or only the listed participants. EXACT: amounts must sum to the expense amount. PERCENTAGE: percentages must sum to 100.")
        @Valid List<SplitEntryRequest> splits
) {

    public record SplitEntryRequest(
            @Schema(description = "UUID of the participant", example = "00000000-0000-0000-0000-000000000001")
            @NotNull UUID participantId,
            @Schema(description = "Exact share; used with EXACT splits", example = "15.00")
            BigDecimal amount,
            @Schema(description = "Share percentage; used with PERCENTAGE splits", example = "50")
            BigDecimal percentage
    ) {
    }
}
