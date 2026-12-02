package com.tridims.splitbill.expense.domain;

import com.tridims.splitbill.common.exception.InvalidRequestException;
import com.tridims.splitbill.common.money.Money;
import com.tridims.splitbill.expense.SplitType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class SplitCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int MAX_PERCENTAGE_SCALE = 4;
    private static final int INTERMEDIATE_SCALE = 10;

    public List<ResolvedShare> calculate(BigDecimal totalAmount, SplitType splitType, List<SplitItem> items) {
        BigDecimal normalizedTotal = Money.requirePositive(totalAmount, "amount");
        if (splitType == null) {
            throw new InvalidRequestException("splitType is required");
        }
        if (items == null || items.isEmpty()) {
            throw new InvalidRequestException("split items must not be empty");
        }

        validateParticipants(items);

        List<ResolvedShare> resolved = switch (splitType) {
            case EQUAL -> calculateEqual(normalizedTotal, items);
            case PERCENTAGE -> calculatePercentage(normalizedTotal, items);
            case EXACT -> calculateExact(normalizedTotal, items);
        };

        List<ResolvedShare> sorted = resolved.stream()
                .sorted(Comparator.comparing(ResolvedShare::participantId))
                .toList();

        assertConservation(normalizedTotal, sorted);
        return sorted;
    }

    private void validateParticipants(List<SplitItem> items) {
        Set<UUID> seen = new HashSet<>();
        for (SplitItem item : items) {
            if (item == null || item.participantId() == null) {
                throw new InvalidRequestException("participantId is required for every split item");
            }
            if (!seen.add(item.participantId())) {
                throw new InvalidRequestException("duplicate participantId: " + item.participantId());
            }
        }
    }

    private List<ResolvedShare> calculateEqual(BigDecimal totalAmount, List<SplitItem> items) {
        List<SplitItem> sortedItems = items.stream()
                .sorted(Comparator.comparing(SplitItem::participantId))
                .toList();

        BigDecimal count = BigDecimal.valueOf(sortedItems.size());
        BigDecimal floor = totalAmount.divide(count, Money.SCALE, RoundingMode.DOWN);
        int remainderCents = totalAmount.subtract(floor.multiply(count))
                .movePointRight(Money.SCALE)
                .intValueExact();

        List<ResolvedShare> shares = new ArrayList<>(sortedItems.size());
        for (int i = 0; i < sortedItems.size(); i++) {
            BigDecimal shareAmount = i < remainderCents ? floor.add(Money.ONE_CENT) : floor;
            shares.add(new ResolvedShare(sortedItems.get(i).participantId(), shareAmount, null));
        }
        return shares;
    }

    private List<ResolvedShare> calculatePercentage(BigDecimal totalAmount, List<SplitItem> items) {
        BigDecimal percentageSum = BigDecimal.ZERO;
        List<PercentageCandidate> candidates = new ArrayList<>(items.size());
        BigDecimal floorSum = Money.ZERO;

        for (SplitItem item : items) {
            BigDecimal pct = item.percentage();
            if (pct == null) {
                throw new InvalidRequestException("percentage is required for PERCENTAGE split");
            }
            if (pct.compareTo(BigDecimal.ZERO) <= 0) {
                throw new InvalidRequestException("percentage must be greater than zero");
            }
            if (pct.stripTrailingZeros().scale() > MAX_PERCENTAGE_SCALE) {
                throw new InvalidRequestException("percentage must have at most 4 decimal places");
            }
            percentageSum = percentageSum.add(pct);

            BigDecimal raw = totalAmount.multiply(pct).divide(HUNDRED, INTERMEDIATE_SCALE, RoundingMode.DOWN);
            BigDecimal floor = raw.setScale(Money.SCALE, RoundingMode.DOWN);
            BigDecimal fraction = raw.subtract(floor);
            floorSum = floorSum.add(floor);
            candidates.add(new PercentageCandidate(item.participantId(), pct, floor, fraction));
        }

        if (percentageSum.compareTo(HUNDRED) != 0) {
            throw new InvalidRequestException("percentages must sum to 100");
        }

        int remainderCents = totalAmount.subtract(floorSum)
                .movePointRight(Money.SCALE)
                .intValueExact();

        candidates.sort(Comparator.comparing(PercentageCandidate::fraction).reversed()
                .thenComparing(PercentageCandidate::participantId));

        Map<UUID, ResolvedShare> resolvedByParticipant = new HashMap<>(candidates.size());
        for (int i = 0; i < candidates.size(); i++) {
            PercentageCandidate candidate = candidates.get(i);
            BigDecimal shareAmount = i < remainderCents
                    ? candidate.floor().add(Money.ONE_CENT)
                    : candidate.floor();
            resolvedByParticipant.put(
                    candidate.participantId(),
                    new ResolvedShare(candidate.participantId(), shareAmount, candidate.percentage())
            );
        }

        return new ArrayList<>(resolvedByParticipant.values());
    }

    private List<ResolvedShare> calculateExact(BigDecimal totalAmount, List<SplitItem> items) {
        BigDecimal sum = Money.ZERO;
        List<ResolvedShare> shares = new ArrayList<>(items.size());

        for (SplitItem item : items) {
            BigDecimal exactAmount = Money.requirePositive(item.amount(), "split amount");
            sum = sum.add(exactAmount);
            shares.add(new ResolvedShare(item.participantId(), exactAmount, null));
        }

        if (sum.compareTo(totalAmount) != 0) {
            throw new InvalidRequestException("exact split amounts must sum to total amount");
        }

        return shares;
    }

    private void assertConservation(BigDecimal expectedTotal, List<ResolvedShare> shares) {
        BigDecimal actualSum = shares.stream()
                .map(ResolvedShare::shareAmount)
                .reduce(Money.ZERO, BigDecimal::add);
        if (actualSum.compareTo(expectedTotal) != 0) {
            throw new IllegalStateException(
                    "Split conservation invariant violated: expected " + expectedTotal + ", got " + actualSum
            );
        }
    }

    private record PercentageCandidate(UUID participantId, BigDecimal percentage, BigDecimal floor, BigDecimal fraction) {
    }
}
