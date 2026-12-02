package com.tridims.splitbill.settlement.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SettlementResponse(
        UUID groupId,
        String groupName,
        BigDecimal totalExpenses,
        @Schema(description = "Informational only; does not change participant balances or transfers.")
        int serviceChargePct,
        @Schema(description = "Informational only; does not change participant balances or transfers.")
        BigDecimal serviceChargeAmount,
        List<BalanceResponse> balances,
        List<TransferResponse> transfers
) {
}
