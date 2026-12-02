package com.tridims.splitbill.common.money;

import com.tridims.splitbill.common.exception.InvalidRequestException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {

    public static final int SCALE = 2;
    public static final BigDecimal ZERO = new BigDecimal("0.00");
    public static final BigDecimal ONE_CENT = new BigDecimal("0.01");

    private Money() {
    }

    public static BigDecimal normalize(BigDecimal value) {
        if (value == null) {
            throw new InvalidRequestException("amount is required");
        }
        if (value.stripTrailingZeros().scale() > SCALE) {
            throw new InvalidRequestException("amount must have at most 2 decimal places");
        }
        return value.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    public static BigDecimal requirePositive(BigDecimal value, String fieldName) {
        String label = (fieldName == null || fieldName.isBlank()) ? "amount" : fieldName;
        if (value == null) {
            throw new InvalidRequestException(label + " is required");
        }
        if (value.stripTrailingZeros().scale() > SCALE) {
            throw new InvalidRequestException(label + " must have at most 2 decimal places");
        }
        BigDecimal normalized = value.setScale(SCALE, RoundingMode.UNNECESSARY);
        if (normalized.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException(label + " must be greater than zero");
        }
        return normalized;
    }

    public static BigDecimal roundHalfUp(BigDecimal value) {
        if (value == null) {
            throw new InvalidRequestException("amount is required");
        }
        return value.setScale(SCALE, RoundingMode.HALF_UP);
    }
}
