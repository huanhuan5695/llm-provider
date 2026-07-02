package com.joker.llmprovider.core.transform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JsonBodyTransformServiceTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final JsonBodyTransformService service = new JsonBodyTransformService(objectMapper);

    @Test
    void prependsSystemMessageAndAppendsTool() throws Exception {
        ObjectNode body = (ObjectNode) objectMapper.readTree("""
            {
              "model": "demo",
              "messages": [{"role": "user", "content": "hello"}],
              "tools": []
            }
            """);

        service.apply(body, List.of(
            TransformRule.body("/messages", TransformOperation.PREPEND, """
                {"role":"system","content":"follow policy"}
                """, 10),
            TransformRule.body("/tools", TransformOperation.APPEND, """
                {"type":"function","function":{"name":"search_docs"}}
                """, 20)
        ));

        assertThat(body.at("/messages/0/role").asText()).isEqualTo("system");
        assertThat(body.at("/messages/1/role").asText()).isEqualTo("user");
        assertThat(body.at("/tools/0/function/name").asText()).isEqualTo("search_docs");
    }

    @Test
    void setDoesNotOverrideExistingValueButOverrideDoes() throws Exception {
        ObjectNode body = (ObjectNode) objectMapper.readTree("""
            {"temperature": 0.8}
            """);

        service.apply(body, List.of(
            TransformRule.body("/temperature", TransformOperation.SET, "0.2", 10),
            TransformRule.body("/top_p", TransformOperation.SET, "0.9", 20),
            TransformRule.body("/stream", TransformOperation.OVERRIDE, "true", 30)
        ));

        assertThat(body.at("/temperature").asDouble()).isEqualTo(0.8);
        assertThat(body.at("/top_p").asDouble()).isEqualTo(0.9);
        assertThat(body.at("/stream").asBoolean()).isTrue();
    }

    @Test
    void renamesRemovesAndClampsValues() throws Exception {
        ObjectNode body = (ObjectNode) objectMapper.readTree("""
            {"max_tokens": 4096, "debug": true, "temperature": 2.5}
            """);

        service.apply(body, List.of(
            TransformRule.body("/max_tokens", TransformOperation.RENAME, "\"/max_new_tokens\"", 10),
            TransformRule.body("/debug", TransformOperation.REMOVE, null, 20),
            TransformRule.body("/temperature", TransformOperation.CLAMP, "{\"min\":0,\"max\":1}", 30)
        ));

        assertThat(body.has("max_tokens")).isFalse();
        assertThat(body.at("/max_new_tokens").asInt()).isEqualTo(4096);
        assertThat(body.has("debug")).isFalse();
        assertThat(body.at("/temperature").asDouble()).isEqualTo(1.0);
    }
}

