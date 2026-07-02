package com.joker.llmprovider.gateway;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.joker.llmprovider.core.http.ModelHttpClient;
import com.joker.llmprovider.core.http.ModelHttpRequest;
import com.joker.llmprovider.core.http.ModelHttpResponse;
import com.joker.llmprovider.core.http.ModelStreamListener;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayControllerTest {
    private static final AtomicReference<ModelHttpRequest> LAST_UPSTREAM_REQUEST = new AtomicReference<>();
    private static final AtomicReference<ModelHttpResponse> NEXT_UPSTREAM_RESPONSE = new AtomicReference<>();

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void rejectsGatewayCallWithoutBearerToken() throws Exception {
        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/v1/chat/completions"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                    {"model":"missing-auth-model","messages":[{"role":"user","content":"ping"}]}
                    """))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(response.statusCode()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
    }

    @Test
    void forwardsScopedOpenAiChatRequestWithProviderCredentials() throws Exception {
        LAST_UPSTREAM_REQUEST.set(null);
        NEXT_UPSTREAM_RESPONSE.set(new ModelHttpResponse(
            200,
            Map.of("content-type", List.of("application/json")),
            "{\"choices\":[{\"message\":{\"content\":\"pong\"}}]}".getBytes(),
            Duration.ofMillis(42)
        ));
        String suffix = String.valueOf(System.nanoTime());
        String username = "gateway-owner-" + suffix;
        String modelCode = "gateway-model-" + suffix;
        createUserAsRoot(username);
        createModelAs(
            username,
            modelCode,
            "Gateway Provider " + suffix,
            "gpt-upstream-" + suffix,
            "OPENAI_CHAT",
            "provider-secret-" + suffix
        );
        String token = createApiKeyAs(username, "Gateway Key " + suffix, List.of(modelCode));

        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/v1/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString("""
                    {"model":"%s","messages":[{"role":"user","content":"ping"}],"temperature":0.2}
                    """.formatted(modelCode)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(response.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(objectMapper.readTree(response.body()).at("/choices/0/message/content").asText()).isEqualTo("pong");

        ModelHttpRequest upstream = LAST_UPSTREAM_REQUEST.get();
        assertThat(upstream).isNotNull();
        assertThat(upstream.url()).isEqualTo("https://provider.example/v1/chat/completions");
        assertThat(upstream.headers()).containsEntry("Authorization", "Bearer provider-secret-" + suffix);
        assertThat(objectMapper.readTree(upstream.body()).path("model").asText()).isEqualTo("gpt-upstream-" + suffix);

        List<Map<String, Object>> logs = getList("/api/admin/invocation-logs", "root");
        assertThat(logs).anySatisfy(row -> assertThat(row)
            .containsEntry("modelCode", modelCode)
            .containsEntry("username", username)
            .containsEntry("status", "SUCCESS"));
    }

    @Test
    void rejectsModelOutsideApiKeyScope() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        String username = "gateway-scope-" + suffix;
        String allowedModel = "gateway-allowed-" + suffix;
        String deniedModel = "gateway-denied-" + suffix;
        createUserAsRoot(username);
        createModelAs(username, allowedModel, "Allowed Provider " + suffix, "allowed-upstream", "OPENAI_CHAT", "allowed-secret");
        createModelAs(username, deniedModel, "Denied Provider " + suffix, "denied-upstream", "OPENAI_CHAT", "denied-secret");
        String token = createApiKeyAs(username, "Scoped Gateway Key " + suffix, List.of(allowedModel));

        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/v1/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString("""
                    {"model":"%s","messages":[{"role":"user","content":"ping"}]}
                    """.formatted(deniedModel)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(response.statusCode()).isEqualTo(HttpStatus.FORBIDDEN.value());
    }

    @Test
    void logsProviderFailureAndPassesThroughStatus() throws Exception {
        NEXT_UPSTREAM_RESPONSE.set(new ModelHttpResponse(
            429,
            Map.of("content-type", List.of("application/json")),
            "{\"error\":{\"message\":\"rate limited\"}}".getBytes(),
            Duration.ofMillis(17)
        ));
        String suffix = String.valueOf(System.nanoTime());
        String username = "gateway-failure-" + suffix;
        String modelCode = "gateway-failing-model-" + suffix;
        createUserAsRoot(username);
        createModelAs(username, modelCode, "Failure Provider " + suffix, "failure-upstream", "OPENAI_CHAT", "failure-secret");
        String token = createApiKeyAs(username, "Failure Gateway Key " + suffix, List.of(modelCode));

        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/v1/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString("""
                    {"model":"%s","messages":[{"role":"user","content":"ping"}]}
                    """.formatted(modelCode)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(response.statusCode()).isEqualTo(429);
        assertThat(response.body()).contains("rate limited");

        List<Map<String, Object>> logs = getList("/api/admin/invocation-logs", "root");
        assertThat(logs).anySatisfy(row -> assertThat(row)
            .containsEntry("modelCode", modelCode)
            .containsEntry("username", username)
            .containsEntry("status", "FAILED"));
    }

    private void createUserAsRoot(String username) throws Exception {
        Map<String, Object> payload = Map.of(
            "username", username,
            "displayName", username,
            "email", username + "@example.test",
            "password", "ChangeMe123!",
            "roleCode", "USER"
        );

        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/users"))
                .header("Content-Type", "application/json")
                .header("X-Console-User", "root")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(response.statusCode()).isEqualTo(HttpStatus.CREATED.value());
    }

    private void createModelAs(
        String username,
        String modelCode,
        String providerName,
        String providerModelCode,
        String protocolType,
        String providerSecret
    ) throws Exception {
        Map<String, Object> payload = Map.of(
            "modelCode", modelCode,
            "displayName", modelCode,
            "providerName", providerName,
            "providerType", "OPENAI",
            "endpoint", "https://provider.example/v1",
            "providerSecret", providerSecret,
            "providerModelCode", providerModelCode,
            "protocolType", protocolType,
            "supportStream", false
        );

        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/models"))
                .header("Content-Type", "application/json")
                .header("X-Console-User", username)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(response.statusCode()).isEqualTo(HttpStatus.CREATED.value());
    }

    private String createApiKeyAs(String username, String name, List<String> modelCodes) throws Exception {
        Map<String, Object> payload = Map.of(
            "name", name,
            "modelCodes", modelCodes,
            "expiresAt", "2030-01-01T00:00:00Z"
        );

        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/api-keys"))
                .header("Content-Type", "application/json")
                .header("X-Console-User", username)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(response.statusCode()).isEqualTo(HttpStatus.CREATED.value());
        Map<String, Object> created = objectMapper.readValue(response.body(), new TypeReference<>() {
        });
        return (String) created.get("token");
    }

    private List<Map<String, Object>> getList(String path, String username) throws Exception {
        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("X-Console-User", username)
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(response.statusCode()).isEqualTo(HttpStatus.OK.value());
        return objectMapper.readValue(response.body(), new TypeReference<>() {
        });
    }

    @TestConfiguration
    static class GatewayTestConfiguration {
        @Bean
        @Primary
        ModelHttpClient gatewayModelHttpClient() {
            return new ModelHttpClient() {
                @Override
                public ModelHttpResponse execute(ModelHttpRequest request) {
                    LAST_UPSTREAM_REQUEST.set(request);
                    ModelHttpResponse response = NEXT_UPSTREAM_RESPONSE.get();
                    return response == null
                        ? new ModelHttpResponse(200, Map.of(), "{}".getBytes(), Duration.ofMillis(1))
                        : response;
                }

                @Override
                public CompletableFuture<ModelHttpResponse> executeAsync(ModelHttpRequest request) {
                    return CompletableFuture.completedFuture(execute(request));
                }

                @Override
                public void stream(ModelHttpRequest request, ModelStreamListener listener) {
                    listener.onComplete();
                }
            };
        }
    }
}
