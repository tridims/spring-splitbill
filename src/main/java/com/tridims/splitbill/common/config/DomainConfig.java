package com.tridims.splitbill.common.config;

import com.tridims.splitbill.expense.domain.SplitCalculator;
import com.tridims.splitbill.settlement.domain.ServiceChargeCalculator;
import com.tridims.splitbill.settlement.domain.SettlementCalculator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DomainConfig {

    @Bean
    public SplitCalculator splitCalculator() {
        return new SplitCalculator();
    }

    @Bean
    public SettlementCalculator settlementCalculator() {
        return new SettlementCalculator();
    }

    @Bean
    public ServiceChargeCalculator serviceChargeCalculator() {
        return new ServiceChargeCalculator();
    }
}
