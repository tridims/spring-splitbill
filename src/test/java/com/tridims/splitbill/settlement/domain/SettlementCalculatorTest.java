package com.tridims.splitbill.settlement.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SettlementCalculatorTest {

    private static final UUID P1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID P2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID P3 = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID P4 = UUID.fromString("00000000-0000-0000-0000-000000000004");

    private final SettlementCalculator calculator = new SettlementCalculator();

    @Test
    void greedyMatching_pairsLargestDebtorWithLargestCreditor() {
        List<ParticipantBalance> balances = List.of(
                new ParticipantBalance(P1, "Alice", new BigDecimal("150.00"), new BigDecimal("50.00"), new BigDecimal("100.00")),
                new ParticipantBalance(P2, "Bob", new BigDecimal("90.00"), new BigDecimal("50.00"), new BigDecimal("40.00")),
                new ParticipantBalance(P3, "Charlie", new BigDecimal("0.00"), new BigDecimal("90.00"), new BigDecimal("-90.00")),
                new ParticipantBalance(P4, "Diana", new BigDecimal("0.00"), new BigDecimal("50.00"), new BigDecimal("-50.00"))
        );

        List<Transfer> transfers = calculator.calculateTransfers(balances);

        assertThat(transfers).hasSize(3);
        assertThat(transfers).containsExactly(
                new Transfer(P3, "Charlie", P1, "Alice", new BigDecimal("90.00")),
                new Transfer(P4, "Diana", P2, "Bob", new BigDecimal("40.00")),
                new Transfer(P4, "Diana", P1, "Alice", new BigDecimal("10.00"))
        );

        Map<UUID, BigDecimal> remaining = new HashMap<>();
        for (ParticipantBalance balance : balances) {
            remaining.put(balance.participantId(), balance.netBalance());
        }
        for (Transfer transfer : transfers) {
            remaining.compute(transfer.fromParticipantId(), (id, cur) -> cur.add(transfer.amount()));
            remaining.compute(transfer.toParticipantId(), (id, cur) -> cur.subtract(transfer.amount()));
        }
        assertThat(remaining.values()).allSatisfy(v -> assertThat(v).isEqualByComparingTo("0.00"));
    }

    @Test
    void circularDebts_cancelOutToZeroTransfers() {
        List<ParticipantBalance> balances = List.of(
                new ParticipantBalance(P1, "Alice", new BigDecimal("50.00"), new BigDecimal("50.00"), new BigDecimal("0.00")),
                new ParticipantBalance(P2, "Bob", new BigDecimal("50.00"), new BigDecimal("50.00"), new BigDecimal("0.00")),
                new ParticipantBalance(P3, "Charlie", new BigDecimal("50.00"), new BigDecimal("50.00"), new BigDecimal("0.00"))
        );

        List<Transfer> transfers = calculator.calculateTransfers(balances);

        assertThat(transfers).isEmpty();
    }

    @Test
    void noExpenses_returnsEmptyTransfers() {
        List<ParticipantBalance> balances = List.of(
                new ParticipantBalance(P1, "Alice", new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("0.00")),
                new ParticipantBalance(P2, "Bob", new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("0.00"))
        );

        assertThat(calculator.calculateTransfers(balances)).isEmpty();
        assertThat(calculator.calculateTransfers(List.of())).isEmpty();
        assertThat(calculator.calculateTransfers(null)).isEmpty();
    }

    @Test
    void tieBreaking_isDeterministicByParticipantId() {
        List<ParticipantBalance> balances = List.of(
                new ParticipantBalance(P3, "Charlie", new BigDecimal("0.00"), new BigDecimal("50.00"), new BigDecimal("-50.00")),
                new ParticipantBalance(P2, "Bob", new BigDecimal("0.00"), new BigDecimal("50.00"), new BigDecimal("-50.00")),
                new ParticipantBalance(P1, "Alice", new BigDecimal("100.00"), new BigDecimal("0.00"), new BigDecimal("100.00"))
        );

        List<Transfer> transfers = calculator.calculateTransfers(balances);

        assertThat(transfers).containsExactly(
                new Transfer(P2, "Bob", P1, "Alice", new BigDecimal("50.00")),
                new Transfer(P3, "Charlie", P1, "Alice", new BigDecimal("50.00"))
        );
    }

    @Test
    void unbalancedLedger_throwsIllegalStateException() {
        List<ParticipantBalance> balances = List.of(
                new ParticipantBalance(P1, "Alice", new BigDecimal("100.00"), new BigDecimal("50.00"), new BigDecimal("50.00")),
                new ParticipantBalance(P2, "Bob", new BigDecimal("0.00"), new BigDecimal("40.00"), new BigDecimal("-40.00"))
        );

        assertThatThrownBy(() -> calculator.calculateTransfers(balances))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Net balances must sum to zero");
    }
}
