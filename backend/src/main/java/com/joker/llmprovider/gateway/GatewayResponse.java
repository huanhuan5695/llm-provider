package com.joker.llmprovider.gateway;

import java.util.List;
import java.util.Map;

public record GatewayResponse(
    int statusCode,
    Map<String, List<String>> headers,
    byte[] body
) {
}
