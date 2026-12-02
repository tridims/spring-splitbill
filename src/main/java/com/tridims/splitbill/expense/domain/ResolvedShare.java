package com.tridims.splitbill.expense.domain;

import java.math.BigDecimal;
import java.util.UUID;

public record ResolvedShare(UUID participantId, BigDecimal shareAmount, BigDecimal splitInput) {
}
