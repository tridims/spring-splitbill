package com.tridims.splitbill.common.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.personalization")
public record PersonalizationProperties(
        @NotBlank String githubUsername
) {
}
