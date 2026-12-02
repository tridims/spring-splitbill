package com.tridims.splitbill.settlement.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record BalanceResponse(
        UUID participantId,
        String name,
        BigDecimal totalPaid,
        BigDecimal totalOwed,
        BigDecimal netBalance
) {
}
