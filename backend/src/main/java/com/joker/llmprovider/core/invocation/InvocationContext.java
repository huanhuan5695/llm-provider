package com.joker.llmprovider.core.invocation;

import java.util.HashMap;
import java.util.Map;

public record InvocationContext(
    String requestId,
    String traceId,
    Long userId,
    Long apiKeyId,
    Long modelId,
    String modelCode,
    String providerCode,
    Long providerLatencyMs,
    Long totalLatencyMs,
    Long promptTokens,
    Long completionTokens,
    Long totalTokens
) {
    public Map<String, String> variables() {
        Map<String, String> variables = new HashMap<>();
        put(variables, "request_id", requestId);
        put(variables, "trace_id", traceId);
        put(variables, "user_id", userId);
        put(variables, "api_key_id", apiKeyId);
        put(variables, "model_id", modelId);
        put(variables, "model_code", modelCode);
        put(variables, "provider_code", providerCode);
        put(variables, "provider_latency_ms", providerLatencyMs);
        put(variables, "total_latency_ms", totalLatencyMs);
        put(variables, "prompt_tokens", promptTokens);
        put(variables, "completion_tokens", completionTokens);
        put(variables, "total_tokens", totalTokens);
        return variables;
    }

    private static void put(Map<String, String> variables, String key, Object value) {
        if (value != null) {
            variables.put(key, String.valueOf(value));
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String requestId;
        private String traceId;
        private Long userId;
        private Long apiKeyId;
        private Long modelId;
        private String modelCode;
        private String providerCode;
        private Long providerLatencyMs;
        private Long totalLatencyMs;
        private Long promptTokens;
        private Long completionTokens;
        private Long totalTokens;

        public Builder requestId(String requestId) {
            this.requestId = requestId;
            return this;
        }

        public Builder modelCode(String modelCode) {
            this.modelCode = modelCode;
            return this;
        }

        public Builder providerCode(String providerCode) {
            this.providerCode = providerCode;
            return this;
        }

        public Builder totalLatencyMs(Long totalLatencyMs) {
            this.totalLatencyMs = totalLatencyMs;
            return this;
        }

        public InvocationContext build() {
            return new InvocationContext(requestId, traceId, userId, apiKeyId, modelId, modelCode, providerCode,
                providerLatencyMs, totalLatencyMs, promptTokens, completionTokens, totalTokens);
        }
    }
}

