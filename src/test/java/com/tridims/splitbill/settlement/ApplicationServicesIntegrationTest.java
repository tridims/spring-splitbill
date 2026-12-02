package com.tridims.splitbill.settlement;

import com.tridims.splitbill.common.exception.ConflictException;
import com.tridims.splitbill.common.exception.InvalidRequestException;
import com.tridims.splitbill.common.exception.ResourceNotFoundException;
import com.tridims.splitbill.expense.ExpenseService;
import com.tridims.splitbill.expense.SplitType;
import com.tridims.splitbill.expense.dto.CreateExpenseRequest;
import com.tridims.splitbill.expense.dto.ExpenseResponse;
import com.tridims.splitbill.group.GroupService;
import com.tridims.splitbill.group.dto.CreateGroupRequest;
import com.tridims.splitbill.group.dto.GroupResponse;
import com.tridims.splitbill.group.dto.ParticipantResponse;
import com.tridims.splitbill.settlement.dto.SettlementResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class ApplicationServicesIntegrationTest {

    @Autowired
    private GroupService groupService;

    @Autowired
    private ExpenseService expenseService;

    @Autowired
    private SettlementService settlementService;

    @Test
    void endToEndGroupExpenseAndSettlementFlowWorksWithOpenInViewFalse() {
        GroupResponse created = groupService.createGroup(
                new CreateGroupRequest("  Dinner Trip  ", List.of(" Charlie ", "Alice", "Bob"))
        );

        assertThat(created.name()).isEqualTo("Dinner Trip");
        assertThat(created.participants())
                .extracting(ParticipantResponse::name)
                .containsExactly("Alice", "Bob", "Charlie");

        GroupResponse fetched = groupService.getGroup(created.id());
        assertThat(fetched.participants()).hasSize(3);

        UUID aliceId = fetched.participants().get(0).id();
        UUID bobId = fetched.participants().get(1).id();
        UUID charlieId = fetched.participants().get(2).id();

        ExpenseResponse equalExpense = expenseService.addExpense(
                created.id(),
                new CreateExpenseRequest(
                        "  Shared Meal  ",
                        new BigDecimal("100.00"),
                        aliceId,
                        SplitType.EQUAL,
                        null
                )
        );
        assertThat(equalExpense.description()).isEqualTo("Shared Meal");
        assertThat(equalExpense.paidByName()).isEqualTo("Alice");
        assertThat(equalExpense.shares()).hasSize(3);

        ExpenseResponse pctExpense = expenseService.addExpense(
                created.id(),
                new CreateExpenseRequest(
                        "Taxi",
                        new BigDecimal("50.00"),
                        bobId,
                        SplitType.PERCENTAGE,
                        List.of(
                                new CreateExpenseRequest.SplitEntryRequest(aliceId, null, new BigDecimal("60")),
                                new CreateExpenseRequest.SplitEntryRequest(charlieId, null, new BigDecimal("40"))
                        )
                )
        );
        assertThat(pctExpense.shares()).hasSize(2);

        List<ExpenseResponse> listed = expenseService.listExpenses(created.id());
        assertThat(listed).hasSize(2);
        assertThat(listed).extracting(ExpenseResponse::description)
                .containsExactly("Shared Meal", "Taxi");

        SettlementResponse settlement = settlementService.getSettlement(created.id());
        assertThat(settlement.totalExpenses()).isEqualByComparingTo("150.00");
        assertThat(settlement.serviceChargePct()).isEqualTo(4);
        assertThat(settlement.serviceChargeAmount()).isEqualByComparingTo("6.00");
        assertThat(settlement.balances()).hasSize(3);
        assertThat(settlement.transfers()).isNotEmpty();
    }

    @Test
    void rejectsDuplicateParticipantNamesAndUnknownIds() {
        assertThatThrownBy(() -> groupService.createGroup(
                new CreateGroupRequest("Trip", List.of("Alice", " alice "))
        )).isInstanceOf(ConflictException.class);

        UUID missingId = UUID.randomUUID();
        assertThatThrownBy(() -> groupService.getGroup(missingId))
                .isInstanceOf(ResourceNotFoundException.class);

        GroupResponse group = groupService.createGroup(
                new CreateGroupRequest("Solo Check", List.of("Alice", "Bob"))
        );
        UUID outsider = UUID.randomUUID();
        assertThatThrownBy(() -> expenseService.addExpense(
                group.id(),
                new CreateExpenseRequest("Snacks", new BigDecimal("10.00"), outsider, SplitType.EQUAL, null)
        )).isInstanceOf(InvalidRequestException.class);
    }
}
