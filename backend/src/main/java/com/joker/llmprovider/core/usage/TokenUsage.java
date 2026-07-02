package com.joker.llmprovider.core.usage;

public record TokenUsage(
    Long promptTokens,
    Long completionTokens,
    Long totalTokens,
    TokenUsageSource source
) {
    public static TokenUsage unknown() {
        return new TokenUsage(null, null, null, TokenUsageSource.UNKNOWN);
    }
}

