package com.joker.llmprovider.core.transform;

import com.joker.llmprovider.core.invocation.InvocationContext;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HeaderTransformServiceTest {
    private final HeaderTransformService service = new HeaderTransformService();

    @Test
    void overridesAppendsAndRemovesHeadersWithContextVariables() {
        Map<String, List<String>> headers = new LinkedHashMap<>();
        headers.put("X-Debug", List.of("true"));
        headers.put("Cache-Control", List.of("no-cache"));

        InvocationContext context = InvocationContext.builder()
            .requestId("req_123")
            .modelCode("qwen-plus")
            .providerCode("qwen")
            .totalLatencyMs(952L)
            .build();

        service.apply(headers, List.of(
            TransformRule.header("X-Request-Id", TransformOperation.OVERRIDE, "\"${request_id}\"", 10),
            TransformRule.header("X-Model", TransformOperation.SET, "\"${model_code}\"", 20),
            TransformRule.header("Cache-Control", TransformOperation.APPEND, "\"private\"", 30),
            TransformRule.header("X-Debug", TransformOperation.REMOVE, null, 40)
        ), context);

        assertThat(headers.get("X-Request-Id")).containsExactly("req_123");
        assertThat(headers.get("X-Model")).containsExactly("qwen-plus");
        assertThat(headers.get("Cache-Control")).containsExactly("no-cache", "private");
        assertThat(headers).doesNotContainKey("X-Debug");
    }
}

