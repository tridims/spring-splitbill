package com.tridims.splitbill.expense.domain;

import java.math.BigDecimal;
import java.util.UUID;

public record SplitItem(UUID participantId, BigDecimal amount, BigDecimal percentage) {
}
