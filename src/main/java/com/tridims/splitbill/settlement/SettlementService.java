package com.tridims.splitbill.settlement;

import com.tridims.splitbill.common.config.PersonalizationProperties;
import com.tridims.splitbill.common.exception.ResourceNotFoundException;
import com.tridims.splitbill.common.money.Money;
import com.tridims.splitbill.expense.Expense;
import com.tridims.splitbill.expense.ExpenseRepository;
import com.tridims.splitbill.expense.ExpenseShare;
import com.tridims.splitbill.group.BillGroup;
import com.tridims.splitbill.group.GroupRepository;
import com.tridims.splitbill.group.Participant;
import com.tridims.splitbill.settlement.domain.ParticipantBalance;
import com.tridims.splitbill.settlement.domain.ServiceCharge;
import com.tridims.splitbill.settlement.domain.ServiceChargeCalculator;
import com.tridims.splitbill.settlement.domain.SettlementCalculator;
import com.tridims.splitbill.settlement.domain.Transfer;
import com.tridims.splitbill.settlement.dto.BalanceResponse;
import com.tridims.splitbill.settlement.dto.SettlementResponse;
import com.tridims.splitbill.settlement.dto.TransferResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SettlementService {

    private final GroupRepository groupRepository;
    private final ExpenseRepository expenseRepository;
    private final SettlementCalculator settlementCalculator;
    private final ServiceChargeCalculator serviceChargeCalculator;
    private final PersonalizationProperties personalizationProperties;

    public SettlementService(
            GroupRepository groupRepository,
            ExpenseRepository expenseRepository,
            SettlementCalculator settlementCalculator,
            ServiceChargeCalculator serviceChargeCalculator,
            PersonalizationProperties personalizationProperties
    ) {
        this.groupRepository = groupRepository;
        this.expenseRepository = expenseRepository;
        this.settlementCalculator = settlementCalculator;
        this.serviceChargeCalculator = serviceChargeCalculator;
        this.personalizationProperties = personalizationProperties;
    }

    @Transactional(readOnly = true)
    public SettlementResponse getSettlement(UUID groupId) {
        BillGroup group = groupRepository.findWithParticipantsById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("group not found: " + groupId));

        List<Participant> sortedParticipants = group.getParticipants().stream()
                .sorted(Comparator.comparing(Participant::getName))
                .toList();

        Map<UUID, BigDecimal> totalPaidByParticipant = new HashMap<>(sortedParticipants.size());
        Map<UUID, BigDecimal> totalOwedByParticipant = new HashMap<>(sortedParticipants.size());
        for (Participant participant : sortedParticipants) {
            totalPaidByParticipant.put(participant.getId(), Money.ZERO);
            totalOwedByParticipant.put(participant.getId(), Money.ZERO);
        }

        List<Expense> expenses = expenseRepository.findByGroupIdOrderByCreatedAtAsc(groupId);
        BigDecimal totalExpenses = Money.ZERO;
        for (Expense expense : expenses) {
            BigDecimal expenseAmount = Money.normalize(expense.getAmount());
            totalExpenses = totalExpenses.add(expenseAmount);
            totalPaidByParticipant.computeIfPresent(
                    expense.getPaidBy().getId(),
                    (id, current) -> current.add(expenseAmount)
            );
            for (ExpenseShare share : expense.getShares()) {
                BigDecimal shareAmount = Money.normalize(share.getShareAmount());
                totalOwedByParticipant.computeIfPresent(
                        share.getParticipant().getId(),
                        (id, current) -> current.add(shareAmount)
                );
            }
        }

        List<ParticipantBalance> balances = sortedParticipants.stream()
                .map(participant -> {
                    BigDecimal paid = totalPaidByParticipant.get(participant.getId());
                    BigDecimal owed = totalOwedByParticipant.get(participant.getId());
                    BigDecimal net = paid.subtract(owed);
                    return new ParticipantBalance(participant.getId(), participant.getName(), paid, owed, net);
                })
                .toList();

        List<Transfer> transfers = settlementCalculator.calculateTransfers(balances);
        ServiceCharge serviceCharge = serviceChargeCalculator.calculate(
                personalizationProperties.githubUsername(),
                totalExpenses
        );

        List<BalanceResponse> balanceResponses = balances.stream()
                .map(b -> new BalanceResponse(
                        b.participantId(),
                        b.name(),
                        b.totalPaid(),
                        b.totalOwed(),
                        b.netBalance()
                ))
                .toList();

        List<TransferResponse> transferResponses = transfers.stream()
                .map(t -> new TransferResponse(
                        t.fromParticipantId(),
                        t.fromName(),
                        t.toParticipantId(),
                        t.toName(),
                        t.amount()
                ))
                .toList();

        return new SettlementResponse(
                group.getId(),
                group.getName(),
                totalExpenses,
                serviceCharge.percentage(),
                serviceCharge.amount(),
                balanceResponses,
                transferResponses
        );
    }
}
