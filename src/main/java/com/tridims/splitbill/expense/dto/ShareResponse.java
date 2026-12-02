package com.tridims.splitbill.expense.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record ShareResponse(
        UUID participantId,
        String participantName,
        BigDecimal shareAmount,
        BigDecimal splitInput
) {
}
