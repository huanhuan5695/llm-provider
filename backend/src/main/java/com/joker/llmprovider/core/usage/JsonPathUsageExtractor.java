package com.joker.llmprovider.core.usage;

import com.fasterxml.jackson.databind.JsonNode;
import com.jayway.jsonpath.JsonPath;

public class JsonPathUsageExtractor {
    public TokenUsage extract(JsonNode body, UsageExtractionRule rule) {
        String json = body.toString();
        Long prompt = readLong(json, rule.promptTokensPath());
        Long completion = readLong(json, rule.completionTokensPath());
        Long total = readLong(json, rule.totalTokensPath());

        if (total == null && prompt != null && completion != null) {
            total = prompt + completion;
        }
        if (prompt == null && completion == null && total == null) {
            return TokenUsage.unknown();
        }
        return new TokenUsage(prompt, completion, total, TokenUsageSource.PROVIDER_USAGE);
    }

    private Long readLong(String json, String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        try {
            Object value = JsonPath.read(json, path);
            if (value instanceof Number number) {
                return number.longValue();
            }
            if (value instanceof String string && !string.isBlank()) {
                return Long.parseLong(string);
            }
            return null;
        } catch (Exception ignored) {
            return null;
        }
    }
}

