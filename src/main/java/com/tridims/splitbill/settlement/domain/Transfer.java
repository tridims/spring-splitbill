package com.tridims.splitbill.settlement.domain;

import java.math.BigDecimal;
import java.util.UUID;

public record Transfer(
        UUID fromParticipantId,
        String fromName,
        UUID toParticipantId,
        String toName,
        BigDecimal amount
) {
}
