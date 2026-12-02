package com.tridims.splitbill.settlement.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServiceChargeCalculatorTest {

    private final ServiceChargeCalculator calculator = new ServiceChargeCalculator();

    @Test
    void exampleUsername_johndoe47_returnsZeroPercent() {
        ServiceCharge charge = calculator.calculate("johndoe47", new BigDecimal("500.00"));

        assertThat(charge.percentage()).isEqualTo(0);
        assertThat(charge.amount()).isEqualByComparingTo("0.00");
        assertThat(charge.amount().scale()).isEqualTo(2);
    }

    @Test
    void configuredUsername_tridims_returnsFourPercent() {
        ServiceCharge lower = calculator.calculate("tridims", new BigDecimal("385.00"));
        ServiceCharge upper = calculator.calculate("TRIDIMS", new BigDecimal("385.00"));
        ServiceCharge padded = calculator.calculate(" tridims ", new BigDecimal("385.00"));

        assertThat(lower).isEqualTo(new ServiceCharge(4, new BigDecimal("15.40")));
        assertThat(upper).isEqualTo(new ServiceCharge(4, new BigDecimal("15.40")));
        assertThat(padded).isEqualTo(new ServiceCharge(4, new BigDecimal("15.40")));
    }

    @Test
    void roundingHalfUp_roundsServiceChargeToTwoDecimals() {
        ServiceCharge charge = calculator.calculate("tridims", new BigDecimal("10.13"));

        assertThat(charge.percentage()).isEqualTo(4);
        assertThat(charge.amount()).isEqualTo(new BigDecimal("0.41"));
    }

    @Test
    void rejectsNullOrBlankUsernameAndNullOrNegativeTotalExpenses() {
        assertThatThrownBy(() -> calculator.calculate(null, new BigDecimal("100.00")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> calculator.calculate("   ", new BigDecimal("100.00")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> calculator.calculate("tridims", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> calculator.calculate("tridims", new BigDecimal("-1.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
