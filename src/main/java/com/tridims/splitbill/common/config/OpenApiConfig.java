package com.tridims.splitbill.common.config;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.json.JsonMapper;
import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI splitBillOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Split Bill API")
                .description("Track shared group expenses and calculate fair settlements. All JSON fields use snake_case.")
                .version("v1"));
    }

    @Bean
    public ModelResolver modelResolver() {
        var mapper = JsonMapper.builder()
                .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .build();
        return new ModelResolver(mapper);
    }
}
