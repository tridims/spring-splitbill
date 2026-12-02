package com.tridims.splitbill.settlement.domain;

import java.math.BigDecimal;

public record ServiceCharge(
        int percentage,
        BigDecimal amount
) {
}
