package com.tridims.splitbill.expense.dto;

import com.tridims.splitbill.expense.SplitType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ExpenseResponse(
        UUID id,
        UUID groupId,
        String description,
        BigDecimal amount,
        UUID paidBy,
        String paidByName,
        SplitType splitType,
        List<ShareResponse> shares,
        Instant createdAt
) {
}
