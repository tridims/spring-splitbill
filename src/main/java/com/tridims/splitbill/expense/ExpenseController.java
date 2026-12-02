package com.tridims.splitbill.expense;

import com.tridims.splitbill.expense.dto.CreateExpenseRequest;
import com.tridims.splitbill.expense.dto.ExpenseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/groups/{groupId}/expenses")
@Tag(name = "Expenses", description = "Record and list group expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an expense", description = "Records an expense and resolves each participant's share")
    public ExpenseResponse addExpense(
            @Parameter(description = "UUID of the group", example = "00000000-0000-0000-0000-000000000001")
            @PathVariable UUID groupId,
            @Valid @RequestBody CreateExpenseRequest request
    ) {
        return expenseService.addExpense(groupId, request);
    }

    @GetMapping
    @Operation(summary = "List group expenses", description = "Returns all expenses recorded for the group")
    public List<ExpenseResponse> listExpenses(
            @Parameter(description = "UUID of the group", example = "00000000-0000-0000-0000-000000000001")
            @PathVariable UUID groupId
    ) {
        return expenseService.listExpenses(groupId);
    }
}
