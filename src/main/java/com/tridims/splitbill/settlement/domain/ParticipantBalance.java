package com.tridims.splitbill.settlement.domain;

import java.math.BigDecimal;
import java.util.UUID;

public record ParticipantBalance(
        UUID participantId,
        String name,
        BigDecimal totalPaid,
        BigDecimal totalOwed,
        BigDecimal netBalance
) {
}
