package com.joker.llmprovider.core.http;

import java.time.Duration;
import java.util.List;
import java.util.Map;

public record ModelHttpResponse(
    int statusCode,
    Map<String, List<String>> headers,
    byte[] body,
    Duration providerLatency
) {
}

