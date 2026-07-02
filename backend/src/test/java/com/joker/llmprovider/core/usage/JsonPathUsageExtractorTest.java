package com.joker.llmprovider.core.usage;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JsonPathUsageExtractorTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final JsonPathUsageExtractor extractor = new JsonPathUsageExtractor();

    @Test
    void extractsOpenAiUsageFields() throws Exception {
        UsageExtractionRule rule = new UsageExtractionRule(
            "$.usage.prompt_tokens",
            "$.usage.completion_tokens",
            "$.usage.total_tokens"
        );

        TokenUsage usage = extractor.extract(objectMapper.readTree("""
            {"usage":{"prompt_tokens":10,"completion_tokens":20,"total_tokens":30}}
            """), rule);

        assertThat(usage.promptTokens()).isEqualTo(10);
        assertThat(usage.completionTokens()).isEqualTo(20);
        assertThat(usage.totalTokens()).isEqualTo(30);
        assertThat(usage.source()).isEqualTo(TokenUsageSource.PROVIDER_USAGE);
    }

    @Test
    void calculatesTotalWhenProviderDoesNotReturnIt() throws Exception {
        UsageExtractionRule rule = new UsageExtractionRule(
            "$.metrics.input_tokens",
            "$.metrics.output_tokens",
            null
        );

        TokenUsage usage = extractor.extract(objectMapper.readTree("""
            {"metrics":{"input_tokens":15,"output_tokens":25}}
            """), rule);

        assertThat(usage.promptTokens()).isEqualTo(15);
        assertThat(usage.completionTokens()).isEqualTo(25);
        assertThat(usage.totalTokens()).isEqualTo(40);
    }
}
