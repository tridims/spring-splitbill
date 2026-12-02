package com.tridims.splitbill.common.money;

import com.tridims.splitbill.common.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void normalizeScalesToTwoDecimalPlaces() {
        assertThat(Money.normalize(new BigDecimal("10"))).isEqualTo(new BigDecimal("10.00"));
        assertThat(Money.normalize(new BigDecimal("10.5"))).isEqualTo(new BigDecimal("10.50"));
        assertThat(Money.normalize(new BigDecimal("10.5000"))).isEqualTo(new BigDecimal("10.50"));
        assertThat(Money.normalize(BigDecimal.ZERO)).isEqualTo(Money.ZERO);
    }

    @Test
    void normalizeRejectsNullAndExcessPrecision() {
        assertThatThrownBy(() -> Money.normalize(null))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> Money.normalize(new BigDecimal("10.005")))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void requirePositiveEnforcesPositiveScaleTwo() {
        assertThat(Money.requirePositive(new BigDecimal("12.3"), "total_amount"))
                .isEqualTo(new BigDecimal("12.30"));
        assertThatThrownBy(() -> Money.requirePositive(null, "total_amount"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("total_amount");
        assertThatThrownBy(() -> Money.requirePositive(BigDecimal.ZERO, "total_amount"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("total_amount");
        assertThatThrownBy(() -> Money.requirePositive(new BigDecimal("-1.00"), "total_amount"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("total_amount");
        assertThatThrownBy(() -> Money.requirePositive(new BigDecimal("1.001"), "total_amount"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("total_amount");
    }

    @Test
    void roundHalfUpRoundsToTwoDecimalPlaces() {
        assertThat(Money.roundHalfUp(new BigDecimal("10.005"))).isEqualTo(new BigDecimal("10.01"));
        assertThat(Money.roundHalfUp(new BigDecimal("10.004"))).isEqualTo(new BigDecimal("10.00"));
    }
}
