package com.joker.llmprovider.core.http;

import java.time.Duration;
import java.util.Map;

public record ModelHttpRequest(
    String url,
    String method,
    Map<String, String> headers,
    byte[] body,
    Duration connectTimeout,
    Duration readTimeout,
    Duration writeTimeout
) {
}

