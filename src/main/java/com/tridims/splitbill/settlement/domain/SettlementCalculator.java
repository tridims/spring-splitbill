package com.tridims.splitbill.settlement.domain;

import com.tridims.splitbill.common.money.Money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.UUID;

public class SettlementCalculator {

    private static final Comparator<Entry> ENTRY_COMPARATOR = Comparator
            .comparing(Entry::amount)
            .reversed()
            .thenComparing(Entry::participantId);

    public List<Transfer> calculateTransfers(List<ParticipantBalance> balances) {
        if (balances == null || balances.isEmpty()) {
            return List.of();
        }

        BigDecimal netSum = Money.ZERO;
        PriorityQueue<Entry> creditors = new PriorityQueue<>(ENTRY_COMPARATOR);
        PriorityQueue<Entry> debtors = new PriorityQueue<>(ENTRY_COMPARATOR);

        for (ParticipantBalance balance : balances) {
            BigDecimal net = Money.normalize(balance.netBalance());
            netSum = netSum.add(net);
            int cmp = net.compareTo(BigDecimal.ZERO);
            if (cmp > 0) {
                creditors.add(new Entry(balance.participantId(), balance.name(), net));
            } else if (cmp < 0) {
                debtors.add(new Entry(balance.participantId(), balance.name(), net.abs()));
            }
        }

        if (netSum.compareTo(BigDecimal.ZERO) != 0) {
            throw new IllegalStateException("Net balances must sum to zero");
        }

        List<Transfer> transfers = new ArrayList<>();
        while (!debtors.isEmpty() && !creditors.isEmpty()) {
            Entry debtor = debtors.poll();
            Entry creditor = creditors.poll();

            BigDecimal transferAmount = Money.normalize(debtor.amount().min(creditor.amount()));
            transfers.add(new Transfer(
                    debtor.participantId(),
                    debtor.name(),
                    creditor.participantId(),
                    creditor.name(),
                    transferAmount
            ));

            BigDecimal debtorRemainder = debtor.amount().subtract(transferAmount);
            if (debtorRemainder.compareTo(BigDecimal.ZERO) > 0) {
                debtors.offer(new Entry(debtor.participantId(), debtor.name(), debtorRemainder));
            }

            BigDecimal creditorRemainder = creditor.amount().subtract(transferAmount);
            if (creditorRemainder.compareTo(BigDecimal.ZERO) > 0) {
                creditors.offer(new Entry(creditor.participantId(), creditor.name(), creditorRemainder));
            }
        }

        return List.copyOf(transfers);
    }

    private record Entry(UUID participantId, String name, BigDecimal amount) {
    }
}
