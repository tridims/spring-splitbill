package com.tridims.splitbill.expense;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ExpenseRepository extends JpaRepository<Expense, UUID> {

    @EntityGraph(attributePaths = {"paidBy", "shares", "shares.participant"})
    List<Expense> findByGroupIdOrderByCreatedAtAsc(UUID groupId);
}
