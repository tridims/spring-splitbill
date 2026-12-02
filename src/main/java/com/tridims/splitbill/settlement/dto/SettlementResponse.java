package com.tridims.splitbill.settlement.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SettlementResponse(
        UUID groupId,
        String groupName,
        BigDecimal totalExpenses,
        int serviceChargePct,
        BigDecimal serviceChargeAmount,
        List<BalanceResponse> balances,
        List<TransferResponse> transfers
) {
}
