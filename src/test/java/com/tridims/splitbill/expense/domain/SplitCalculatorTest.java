package com.tridims.splitbill.expense.domain;

import com.tridims.splitbill.common.exception.InvalidRequestException;
import com.tridims.splitbill.expense.SplitType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SplitCalculatorTest {

    private static final UUID P1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID P2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID P3 = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private final SplitCalculator calculator = new SplitCalculator();

    @Test
    void equalSplit_indivisibleAmount_distributesRemainderDeterministically() {
        List<SplitItem> items = List.of(
                new SplitItem(P3, null, null),
                new SplitItem(P1, null, null),
                new SplitItem(P2, null, null)
        );

        List<ResolvedShare> shares = calculator.calculate(new BigDecimal("100.00"), SplitType.EQUAL, items);

        assertThat(shares).containsExactly(
                new ResolvedShare(P1, new BigDecimal("33.34"), null),
                new ResolvedShare(P2, new BigDecimal("33.33"), null),
                new ResolvedShare(P3, new BigDecimal("33.33"), null)
        );
        assertThat(sum(shares)).isEqualByComparingTo("100.00");
    }

    @Test
    void equalSplit_singleCentAcrossThree_noNegativeRemainder() {
        List<SplitItem> items = List.of(
                new SplitItem(P2, null, null),
                new SplitItem(P3, null, null),
                new SplitItem(P1, null, null)
        );

        List<ResolvedShare> shares = calculator.calculate(new BigDecimal("0.01"), SplitType.EQUAL, items);

        assertThat(shares).containsExactly(
                new ResolvedShare(P1, new BigDecimal("0.01"), null),
                new ResolvedShare(P2, new BigDecimal("0.00"), null),
                new ResolvedShare(P3, new BigDecimal("0.00"), null)
        );
        assertThat(sum(shares)).isEqualByComparingTo("0.01");
    }

    @Test
    void percentageSplit_hamiltonLargestRemainder_distributesCentsFairly() {
        // 1.00 split 33.3% (P1), 33.3% (P2), 33.4% (P3) -> P3 has largest remainder and gets 0.34
        List<ResolvedShare> oneDollarShares = calculator.calculate(
                new BigDecimal("1.00"),
                SplitType.PERCENTAGE,
                List.of(
                        new SplitItem(P3, null, new BigDecimal("33.4")),
                        new SplitItem(P1, null, new BigDecimal("33.3")),
                        new SplitItem(P2, null, new BigDecimal("33.3"))
                )
        );

        assertThat(oneDollarShares).containsExactly(
                new ResolvedShare(P1, new BigDecimal("0.33"), new BigDecimal("33.3")),
                new ResolvedShare(P2, new BigDecimal("0.33"), new BigDecimal("33.3")),
                new ResolvedShare(P3, new BigDecimal("0.34"), new BigDecimal("33.4"))
        );
        assertThat(sum(oneDollarShares)).isEqualByComparingTo("1.00");

        // 10.00 split 33.33% (P1), 33.34% (P2), 33.33% (P3) -> P2 gets 3.34, others 3.33
        List<ResolvedShare> tenDollarShares = calculator.calculate(
                new BigDecimal("10.00"),
                SplitType.PERCENTAGE,
                List.of(
                        new SplitItem(P1, null, new BigDecimal("33.33")),
                        new SplitItem(P2, null, new BigDecimal("33.34")),
                        new SplitItem(P3, null, new BigDecimal("33.33"))
                )
        );

        assertThat(tenDollarShares).containsExactly(
                new ResolvedShare(P1, new BigDecimal("3.33"), new BigDecimal("33.33")),
                new ResolvedShare(P2, new BigDecimal("3.34"), new BigDecimal("33.34")),
                new ResolvedShare(P3, new BigDecimal("3.33"), new BigDecimal("33.33"))
        );
        assertThat(sum(tenDollarShares)).isEqualByComparingTo("10.00");

        // Equal fractional remainders tie-broken by ascending participantId: 0.01 split 50% / 50%
        List<ResolvedShare> tieBreakShares = calculator.calculate(
                new BigDecimal("0.01"),
                SplitType.PERCENTAGE,
                List.of(
                        new SplitItem(P2, null, new BigDecimal("50")),
                        new SplitItem(P1, null, new BigDecimal("50"))
                )
        );

        assertThat(tieBreakShares).containsExactly(
                new ResolvedShare(P1, new BigDecimal("0.01"), new BigDecimal("50")),
                new ResolvedShare(P2, new BigDecimal("0.00"), new BigDecimal("50"))
        );
        assertThat(sum(tieBreakShares)).isEqualByComparingTo("0.01");
    }

    @Test
    void percentageSplit_sumNotHundred_throwsInvalidRequest() {
        List<SplitItem> items = List.of(
                new SplitItem(P1, null, new BigDecimal("50")),
                new SplitItem(P2, null, new BigDecimal("40"))
        );

        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("100.00"), SplitType.PERCENTAGE, items))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void exactSplit_validSum_preservesExactAmounts() {
        List<SplitItem> items = List.of(
                new SplitItem(P2, new BigDecimal("35.00"), null),
                new SplitItem(P1, new BigDecimal("50.00"), null)
        );

        List<ResolvedShare> shares = calculator.calculate(new BigDecimal("85.00"), SplitType.EXACT, items);

        assertThat(shares).containsExactly(
                new ResolvedShare(P1, new BigDecimal("50.00"), null),
                new ResolvedShare(P2, new BigDecimal("35.00"), null)
        );
        assertThat(sum(shares)).isEqualByComparingTo("85.00");
    }

    @Test
    void exactSplit_sumMismatch_throwsInvalidRequest() {
        List<SplitItem> items = List.of(
                new SplitItem(P1, new BigDecimal("50.00"), null),
                new SplitItem(P2, new BigDecimal("30.00"), null)
        );

        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("85.00"), SplitType.EXACT, items))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void rejectsNonPositiveOrExcessScaleOrDuplicateParticipants() {
        List<SplitItem> validEqual = List.of(new SplitItem(P1, null, null));

        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("0.00"), SplitType.EQUAL, validEqual))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("-5.00"), SplitType.EQUAL, validEqual))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("10.005"), SplitType.EQUAL, validEqual))
                .isInstanceOf(InvalidRequestException.class);

        List<SplitItem> duplicates = List.of(
                new SplitItem(P1, null, null),
                new SplitItem(P1, null, null)
        );
        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("10.00"), SplitType.EQUAL, duplicates))
                .isInstanceOf(InvalidRequestException.class);

        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("10.00"), SplitType.EQUAL, List.of()))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("10.00"), SplitType.EQUAL, null))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("10.00"), null, validEqual))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> calculator.calculate(
                new BigDecimal("10.00"),
                SplitType.EQUAL,
                List.of(new SplitItem(null, null, null))
        )).isInstanceOf(InvalidRequestException.class);
    }

    private static BigDecimal sum(List<ResolvedShare> shares) {
        return shares.stream()
                .map(ResolvedShare::shareAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
