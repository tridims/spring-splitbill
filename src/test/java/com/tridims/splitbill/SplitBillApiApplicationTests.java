package com.tridims.splitbill;

import com.tridims.splitbill.common.config.PersonalizationProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SplitBillApiApplicationTests {

    @Autowired
    private PersonalizationProperties personalizationProperties;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void contextLoads() {
        assertThat(personalizationProperties.githubUsername()).isEqualTo("tridims");
        String json = objectMapper.writeValueAsString(new SampleDto("value"));
        assertThat(json).isEqualTo("{\"sample_field\":\"value\"}");
    }

    private record SampleDto(String sampleField) {
    }
}
