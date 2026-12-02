package com.tridims.splitbill.settlement.domain;

import com.tridims.splitbill.common.money.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public class ServiceChargeCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public ServiceCharge calculate(String githubUsername, BigDecimal totalExpenses) {
        if (githubUsername == null || githubUsername.isBlank()) {
            throw new IllegalArgumentException("githubUsername must not be null or blank");
        }
        if (totalExpenses == null || totalExpenses.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("totalExpenses must not be null or negative");
        }

        String normalized = githubUsername.trim().toLowerCase(Locale.ROOT);
        int percentage = normalized.chars().sum() % 10;
        BigDecimal amount = totalExpenses
                .multiply(BigDecimal.valueOf(percentage))
                .divide(HUNDRED, Money.SCALE, RoundingMode.HALF_UP);

        return new ServiceCharge(percentage, amount);
    }
}
