package com.tridims.splitbill;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SplitBillFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullSplitBillLifecycle_computesExactSettlementAndServiceCharge() throws Exception {
        // 1. POST /api/v1/groups -> 201 Created
        String createGroupPayload = """
                {
                  "name": "Bali Trip",
                  "participants": ["Alice", "Bob", "Charlie"]
                }
                """;

        MvcResult createGroupResult = mockMvc.perform(post("/api/v1/groups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createGroupPayload))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdGroup = objectMapper.readTree(createGroupResult.getResponse().getContentAsString());
        String groupId = createdGroup.get("id").asString();
        assertThat(UUID.fromString(groupId)).isNotNull();
        assertThat(createdGroup.get("name").asString()).isEqualTo("Bali Trip");
        assertThat(createdGroup.get("participants")).hasSize(3);
        assertThat(createdGroup.get("created_at").asString()).isNotBlank();

        Map<String, String> participantIds = new HashMap<>();
        for (JsonNode participant : createdGroup.get("participants")) {
            participantIds.put(participant.get("name").asString(), participant.get("id").asString());
        }
        String aliceId = participantIds.get("Alice");
        String bobId = participantIds.get("Bob");
        String charlieId = participantIds.get("Charlie");
        assertThat(aliceId).isNotBlank();
        assertThat(bobId).isNotBlank();
        assertThat(charlieId).isNotBlank();

        // 2. GET /api/v1/groups/{id} -> 200 OK
        MvcResult getGroupResult = mockMvc.perform(get("/api/v1/groups/{groupId}", groupId))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode fetchedGroup = objectMapper.readTree(getGroupResult.getResponse().getContentAsString());
        assertThat(fetchedGroup.get("id").asString()).isEqualTo(groupId);
        assertThat(fetchedGroup.get("name").asString()).isEqualTo("Bali Trip");
        assertThat(fetchedGroup.get("participants")).hasSize(3);
        assertThat(Instant.parse(fetchedGroup.get("created_at").asString()))
                .isCloseTo(Instant.parse(createdGroup.get("created_at").asString()), within(1, ChronoUnit.MILLIS));

        // 3. GET /api/v1/groups/{id}/settlement with zero expenses -> 200 OK
        MvcResult emptySettlementResult = mockMvc.perform(get("/api/v1/groups/{groupId}/settlement", groupId))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode emptySettlement = objectMapper.readTree(emptySettlementResult.getResponse().getContentAsString());
        assertThat(emptySettlement.get("group_id").asString()).isEqualTo(groupId);
        assertThat(emptySettlement.get("group_name").asString()).isEqualTo("Bali Trip");
        assertThat(decimal(emptySettlement, "total_expenses")).isEqualByComparingTo("0.00");
        assertThat(emptySettlement.get("service_charge_pct").asInt()).isEqualTo(4);
        assertThat(decimal(emptySettlement, "service_charge_amount")).isEqualByComparingTo("0.00");
        assertThat(emptySettlement.get("balances")).hasSize(3);
        for (JsonNode balance : emptySettlement.get("balances")) {
            assertThat(decimal(balance, "total_paid")).isEqualByComparingTo("0.00");
            assertThat(decimal(balance, "total_owed")).isEqualByComparingTo("0.00");
            assertThat(decimal(balance, "net_balance")).isEqualByComparingTo("0.00");
        }
        assertThat(emptySettlement.get("transfers")).isEmpty();

        // 4a. POST /api/v1/groups/{id}/expenses: EQUAL 100.00 paid by Alice, omitted splits -> 201
        String equalExpensePayload = """
                {
                  "description": "Airport taxi",
                  "amount": 100.00,
                  "paid_by": "%s",
                  "split_type": "EQUAL"
                }
                """.formatted(aliceId);

        MvcResult equalExpenseResult = mockMvc.perform(post("/api/v1/groups/{groupId}/expenses", groupId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(equalExpensePayload))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode equalExpense = objectMapper.readTree(equalExpenseResult.getResponse().getContentAsString());
        assertThat(equalExpense.get("group_id").asString()).isEqualTo(groupId);
        assertThat(equalExpense.get("split_type").asString()).isEqualTo("EQUAL");
        assertThat(equalExpense.get("shares")).hasSize(3);
        BigDecimal equalSharesSum = BigDecimal.ZERO;
        for (JsonNode share : equalExpense.get("shares")) {
            equalSharesSum = equalSharesSum.add(decimal(share, "share_amount"));
        }
        assertThat(equalSharesSum).isEqualByComparingTo("100.00");

        // 4b. POST /api/v1/groups/{id}/expenses: EXACT 85.00 paid by Bob for Alice (50.00) and Charlie (35.00) -> 201
        String exactExpensePayload = """
                {
                  "description": "Surf lessons",
                  "amount": 85.00,
                  "paid_by": "%s",
                  "split_type": "EXACT",
                  "splits": [
                    { "participant_id": "%s", "amount": 50.00 },
                    { "participant_id": "%s", "amount": 35.00 }
                  ]
                }
                """.formatted(bobId, aliceId, charlieId);

        mockMvc.perform(post("/api/v1/groups/{groupId}/expenses", groupId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(exactExpensePayload))
                .andExpect(status().isCreated());

        // 4c. POST /api/v1/groups/{id}/expenses: PERCENTAGE 200.00 paid by Alice (50%, 30%, 20%) -> 201
        String percentageExpensePayload = """
                {
                  "description": "Villa dinner",
                  "amount": 200.00,
                  "paid_by": "%s",
                  "split_type": "PERCENTAGE",
                  "splits": [
                    { "participant_id": "%s", "percentage": 50 },
                    { "participant_id": "%s", "percentage": 30 },
                    { "participant_id": "%s", "percentage": 20 }
                  ]
                }
                """.formatted(aliceId, aliceId, bobId, charlieId);

        mockMvc.perform(post("/api/v1/groups/{groupId}/expenses", groupId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(percentageExpensePayload))
                .andExpect(status().isCreated());

        // 5. GET /api/v1/groups/{id}/expenses -> 200 OK, all 3 expenses with snake_case shares
        MvcResult listExpensesResult = mockMvc.perform(get("/api/v1/groups/{groupId}/expenses", groupId))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode expenses = objectMapper.readTree(listExpensesResult.getResponse().getContentAsString());
        assertThat(expenses).hasSize(3);
        for (JsonNode expense : expenses) {
            assertThat(expense.has("paid_by")).isTrue();
            assertThat(expense.has("paid_by_name")).isTrue();
            assertThat(expense.has("split_type")).isTrue();
            assertThat(expense.has("created_at")).isTrue();
            assertThat(expense.get("shares").size()).isGreaterThanOrEqualTo(2);
            for (JsonNode share : expense.get("shares")) {
                assertThat(share.has("participant_id")).isTrue();
                assertThat(share.has("participant_name")).isTrue();
                assertThat(share.has("share_amount")).isTrue();
            }
        }

        // 6. GET /api/v1/groups/{id}/settlement -> 200 OK
        MvcResult settlementResult = mockMvc.perform(get("/api/v1/groups/{groupId}/settlement", groupId))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode settlement = objectMapper.readTree(settlementResult.getResponse().getContentAsString());
        assertThat(decimal(settlement, "total_expenses")).isEqualByComparingTo("385.00");
        assertThat(settlement.get("service_charge_pct").asInt()).isEqualTo(4);
        assertThat(decimal(settlement, "service_charge_amount")).isEqualByComparingTo("15.40");

        BigDecimal aliceNetBalance = null;
        for (JsonNode balance : settlement.get("balances")) {
            if ("Alice".equals(balance.get("name").asString())) {
                aliceNetBalance = decimal(balance, "net_balance");
            }
        }
        assertThat(aliceNetBalance).isNotNull();
        assertThat(aliceNetBalance).isGreaterThan(BigDecimal.ZERO);

        JsonNode transfers = settlement.get("transfers");
        assertThat(transfers).hasSize(2);
        assertThat(transfers.get(0).get("from_name").asString()).isEqualTo("Charlie");
        assertThat(transfers.get(0).get("to_name").asString()).isEqualTo("Alice");
        assertThat(transfers.get(1).get("from_name").asString()).isEqualTo("Bob");
        assertThat(transfers.get(1).get("to_name").asString()).isEqualTo("Alice");

        BigDecimal transferSum = decimal(transfers.get(0), "amount")
                .add(decimal(transfers.get(1), "amount"));
        assertThat(transferSum).isEqualByComparingTo(aliceNetBalance);
    }

    @Test
    void validationAndErrorHandling_returnsProblemDetail() throws Exception {
        // Duplicate participant names -> 409 Conflict
        MvcResult duplicateResult = mockMvc.perform(post("/api/v1/groups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Duplicate Group",
                                  "participants": ["Alice", " alice "]
                                }
                                """))
                .andExpect(status().isConflict())
                .andReturn();

        JsonNode duplicateProblem = objectMapper.readTree(duplicateResult.getResponse().getContentAsString());
        assertThat(duplicateProblem.get("status").asInt()).isEqualTo(409);
        assertThat(duplicateProblem.get("title").asString()).isNotBlank();
        assertThat(duplicateProblem.get("detail").asString()).isNotBlank();

        // Bean validation error (blank group name) -> 400 Bad Request with errors
        MvcResult blankNameResult = mockMvc.perform(post("/api/v1/groups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "   ",
                                  "participants": ["Alice", "Bob"]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andReturn();

        JsonNode blankNameProblem = objectMapper.readTree(blankNameResult.getResponse().getContentAsString());
        assertThat(blankNameProblem.get("status").asInt()).isEqualTo(400);
        assertThat(blankNameProblem.get("title").asString()).isNotBlank();
        assertThat(blankNameProblem.get("detail").asString()).isNotBlank();
        assertThat(blankNameProblem.has("errors")).isTrue();
        assertThat(blankNameProblem.get("errors").has("name")).isTrue();

        // Unknown group ID -> 404 Not Found
        UUID unknownGroupId = UUID.randomUUID();
        MvcResult notFoundResult = mockMvc.perform(get("/api/v1/groups/{groupId}", unknownGroupId))
                .andExpect(status().isNotFound())
                .andReturn();

        JsonNode notFoundProblem = objectMapper.readTree(notFoundResult.getResponse().getContentAsString());
        assertThat(notFoundProblem.get("status").asInt()).isEqualTo(404);
        assertThat(notFoundProblem.get("title").asString()).isNotBlank();
        assertThat(notFoundProblem.get("detail").asString()).isNotBlank();

        // Create a valid group for expense error scenarios
        MvcResult groupResult = mockMvc.perform(post("/api/v1/groups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Error Test Group",
                                  "participants": ["Alice", "Bob"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode group = objectMapper.readTree(groupResult.getResponse().getContentAsString());
        String groupId = group.get("id").asString();
        String aliceId = group.get("participants").get(0).get("id").asString();
        String bobId = group.get("participants").get(1).get("id").asString();

        // Excess monetary scale (10.005) -> 400 Bad Request
        MvcResult scaleErrorResult = mockMvc.perform(post("/api/v1/groups/{groupId}/expenses", groupId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Invalid precision",
                                  "amount": 10.005,
                                  "paid_by": "%s",
                                  "split_type": "EQUAL"
                                }
                                """.formatted(aliceId)))
                .andExpect(status().isBadRequest())
                .andReturn();

        JsonNode scaleProblem = objectMapper.readTree(scaleErrorResult.getResponse().getContentAsString());
        assertThat(scaleProblem.get("status").asInt()).isEqualTo(400);
        assertThat(scaleProblem.get("title").asString()).isNotBlank();
        assertThat(scaleProblem.get("detail").asString()).isNotBlank();

        // Mismatched EXACT split total -> 400 Bad Request
        MvcResult exactMismatchResult = mockMvc.perform(post("/api/v1/groups/{groupId}/expenses", groupId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Mismatched exact split",
                                  "amount": 100.00,
                                  "paid_by": "%s",
                                  "split_type": "EXACT",
                                  "splits": [
                                    { "participant_id": "%s", "amount": 40.00 },
                                    { "participant_id": "%s", "amount": 50.00 }
                                  ]
                                }
                                """.formatted(aliceId, aliceId, bobId)))
                .andExpect(status().isBadRequest())
                .andReturn();

        JsonNode exactMismatchProblem = objectMapper.readTree(exactMismatchResult.getResponse().getContentAsString());
        assertThat(exactMismatchProblem.get("status").asInt()).isEqualTo(400);
        assertThat(exactMismatchProblem.get("title").asString()).isNotBlank();
        assertThat(exactMismatchProblem.get("detail").asString()).isNotBlank();
    }

    private BigDecimal decimal(JsonNode node, String field) {
        return new BigDecimal(node.get(field).asString());
    }
}
