package com.tridims.splitbill.expense;

import com.tridims.splitbill.common.exception.InvalidRequestException;
import com.tridims.splitbill.common.exception.ResourceNotFoundException;
import com.tridims.splitbill.common.money.Money;
import com.tridims.splitbill.expense.domain.ResolvedShare;
import com.tridims.splitbill.expense.domain.SplitCalculator;
import com.tridims.splitbill.expense.domain.SplitItem;
import com.tridims.splitbill.expense.dto.CreateExpenseRequest;
import com.tridims.splitbill.expense.dto.ExpenseResponse;
import com.tridims.splitbill.expense.dto.ShareResponse;
import com.tridims.splitbill.group.BillGroup;
import com.tridims.splitbill.group.GroupRepository;
import com.tridims.splitbill.group.Participant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ExpenseService {

    private final GroupRepository groupRepository;
    private final ExpenseRepository expenseRepository;
    private final SplitCalculator splitCalculator;

    public ExpenseService(
            GroupRepository groupRepository,
            ExpenseRepository expenseRepository,
            SplitCalculator splitCalculator
    ) {
        this.groupRepository = groupRepository;
        this.expenseRepository = expenseRepository;
        this.splitCalculator = splitCalculator;
    }

    @Transactional
    public ExpenseResponse addExpense(UUID groupId, CreateExpenseRequest request) {
        if (request == null) {
            throw new InvalidRequestException("request must not be null");
        }

        BillGroup group = groupRepository.findWithParticipantsById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("group not found: " + groupId));

        if (request.description() == null || request.description().isBlank()) {
            throw new InvalidRequestException("description must not be blank");
        }
        String description = request.description().trim();

        BigDecimal normalizedAmount = Money.requirePositive(request.amount(), "amount");

        if (request.splitType() == null) {
            throw new InvalidRequestException("splitType is required");
        }

        Map<UUID, Participant> participantsById = group.getParticipants().stream()
                .collect(Collectors.toMap(Participant::getId, Function.identity()));

        Participant paidBy = participantsById.get(request.paidBy());
        if (paidBy == null) {
            throw new InvalidRequestException("paidBy participant does not belong to group: " + request.paidBy());
        }

        List<SplitItem> splitItems = resolveSplitItems(request, group, participantsById);
        List<ResolvedShare> resolvedShares = splitCalculator.calculate(normalizedAmount, request.splitType(), splitItems);

        Expense expense = new Expense(group, paidBy, description, normalizedAmount, request.splitType());
        for (ResolvedShare resolved : resolvedShares) {
            Participant participant = participantsById.get(resolved.participantId());
            expense.addShare(new ExpenseShare(participant, resolved.shareAmount(), resolved.splitInput()));
        }

        Expense saved = expenseRepository.save(expense);
        return toResponse(saved, group.getId());
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponse> listExpenses(UUID groupId) {
        if (!groupRepository.existsById(groupId)) {
            throw new ResourceNotFoundException("group not found: " + groupId);
        }
        return expenseRepository.findByGroupIdOrderByCreatedAtAsc(groupId).stream()
                .map(expense -> toResponse(expense, groupId))
                .toList();
    }

    private List<SplitItem> resolveSplitItems(
            CreateExpenseRequest request,
            BillGroup group,
            Map<UUID, Participant> participantsById
    ) {
        List<CreateExpenseRequest.SplitEntryRequest> splits = request.splits();
        if (request.splitType() == SplitType.EQUAL && (splits == null || splits.isEmpty())) {
            return group.getParticipants().stream()
                    .map(p -> new SplitItem(p.getId(), null, null))
                    .toList();
        }
        if (splits == null || splits.isEmpty()) {
            throw new InvalidRequestException("splits must not be empty for " + request.splitType() + " split");
        }

        List<SplitItem> items = new ArrayList<>(splits.size());
        for (CreateExpenseRequest.SplitEntryRequest entry : splits) {
            if (entry == null || entry.participantId() == null) {
                throw new InvalidRequestException("participantId is required for every split entry");
            }
            if (!participantsById.containsKey(entry.participantId())) {
                throw new InvalidRequestException(
                        "split participant does not belong to group: " + entry.participantId()
                );
            }
            items.add(new SplitItem(entry.participantId(), entry.amount(), entry.percentage()));
        }
        return items;
    }

    private ExpenseResponse toResponse(Expense expense, UUID groupId) {
        List<ShareResponse> shareResponses = expense.getShares().stream()
                .sorted(Comparator.comparing(share -> share.getParticipant().getName()))
                .map(share -> new ShareResponse(
                        share.getParticipant().getId(),
                        share.getParticipant().getName(),
                        share.getShareAmount(),
                        share.getSplitInput()
                ))
                .toList();

        return new ExpenseResponse(
                expense.getId(),
                groupId,
                expense.getDescription(),
                expense.getAmount(),
                expense.getPaidBy().getId(),
                expense.getPaidBy().getName(),
                expense.getSplitType(),
                shareResponses,
                expense.getCreatedAt()
        );
    }
}
