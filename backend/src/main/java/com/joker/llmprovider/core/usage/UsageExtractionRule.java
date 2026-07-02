package com.joker.llmprovider.core.usage;

public record UsageExtractionRule(
    String promptTokensPath,
    String completionTokensPath,
    String totalTokensPath
) {
}

