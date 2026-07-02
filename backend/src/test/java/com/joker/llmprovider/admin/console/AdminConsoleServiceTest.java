package com.joker.llmprovider.admin.console;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joker.llmprovider.bootstrap.RootBootstrapProperties;
import com.joker.llmprovider.core.http.ModelHttpClient;
import com.joker.llmprovider.core.http.ModelHttpRequest;
import com.joker.llmprovider.core.http.ModelHttpResponse;
import com.joker.llmprovider.core.http.ModelStreamListener;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class AdminConsoleServiceTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void forwardsRawJsonBodyForCustomHttpProviderTests() throws Exception {
        ConsoleMapper.ProviderSecretRow provider = new ConsoleMapper.ProviderSecretRow(
            7L,
            "Custom Provider",
            "CUSTOM_HTTP",
            "https://provider.example/invoke",
            "custom-secret",
            "ENABLED"
        );
        ConsoleMapper.ModelProbeRow model = new ConsoleMapper.ModelProbeRow(
            9L,
            7L,
            "custom-model",
            "custom-upstream",
            "CUSTOM_HTTP",
            "ENABLED"
        );
        ConsoleMapper mapper = mapperProxy(provider, model);
        AtomicReference<ModelHttpRequest> upstreamRequest = new AtomicReference<>();
        AdminConsoleService service = new AdminConsoleService(
            mapper,
            new CapturingModelHttpClient(upstreamRequest),
            new ConsoleCurrentUserService(mapper),
            new BCryptPasswordEncoder(),
            new ApiKeyTokenService(new RootBootstrapProperties(
                "root",
                "ChangeMe123!",
                "test-jwt-secret",
                "test-encryption-secret"
            ))
        );

        String rawRequestJson = "{\"input\":\"hello\",\"options\":{\"temperature\":0.2}}";
        AdminConsoleService.ProviderTestResponse response = service.testProvider(
            7L,
            new AdminConsoleService.ProviderTestRequest(9L, rawRequestJson)
        );

        assertThat(response.success()).isTrue();
        assertThat(response.providerModelCode()).isEqualTo("custom-upstream");
        assertThat(upstreamRequest.get()).isNotNull();
        assertThat(upstreamRequest.get().url()).isEqualTo("https://provider.example/invoke");
        assertThat(objectMapper.readTree(upstreamRequest.get().body())).isEqualTo(objectMapper.readTree(rawRequestJson));
        assertThat(upstreamRequest.get().headers()).containsEntry("Authorization", "Bearer custom-secret");
    }

    private static ConsoleMapper mapperProxy(ConsoleMapper.ProviderSecretRow provider, ConsoleMapper.ModelProbeRow model) {
        return (ConsoleMapper) Proxy.newProxyInstance(
            ConsoleMapper.class.getClassLoader(),
            new Class<?>[]{ConsoleMapper.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "findProviderSecret" -> provider;
                case "findModelProbe" -> model;
                case "findFirstEnabledOrdinaryUser" -> new ConsoleMapper.UserIdentityRow(3L, "user", "User", null, false);
                case "listUserRoleCodes" -> List.of("USER");
                case "countProviderByOwner" -> 1L;
                case "toString" -> "ConsoleMapper test proxy";
                default -> {
                    if (method.getReturnType().equals(long.class)) {
                        yield 0L;
                    }
                    if (method.getReturnType().equals(List.class)) {
                        yield Collections.emptyList();
                    }
                    yield null;
                }
            }
        );
    }

    private static class CapturingModelHttpClient implements ModelHttpClient {
        private final AtomicReference<ModelHttpRequest> upstreamRequest;

        private CapturingModelHttpClient(AtomicReference<ModelHttpRequest> upstreamRequest) {
            this.upstreamRequest = upstreamRequest;
        }

        @Override
        public ModelHttpResponse execute(ModelHttpRequest request) {
            upstreamRequest.set(request);
            return new ModelHttpResponse(
                200,
                Map.of("content-type", List.of("application/json")),
                "{\"ok\":true}".getBytes(),
                Duration.ofMillis(12)
            );
        }

        @Override
        public CompletableFuture<ModelHttpResponse> executeAsync(ModelHttpRequest request) {
            return CompletableFuture.completedFuture(execute(request));
        }

        @Override
        public void stream(ModelHttpRequest request, ModelStreamListener listener) {
            listener.onComplete();
        }
    }
}
