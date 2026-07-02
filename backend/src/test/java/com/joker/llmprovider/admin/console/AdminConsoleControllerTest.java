package com.joker.llmprovider.admin.console;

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
class AdminConsoleControllerTest {
    private static final AtomicReference<ModelHttpRequest> LAST_PROVIDER_TEST_REQUEST = new AtomicReference<>();

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void defaultsToOrdinaryUserWhenNoConsoleUserIsProvided() throws Exception {
        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/me"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(response.statusCode()).isEqualTo(HttpStatus.OK.value());
        Map<String, Object> me = objectMapper.readValue(response.body(), new TypeReference<>() {
        });
        assertThat(me).containsEntry("username", "user");
        assertThat((List<String>) me.get("roles")).containsExactly("USER");
        assertThat(me).containsEntry("admin", false);
    }

    @Test
    void ordinaryUserCannotCreateUsers() throws Exception {
        Map<String, Object> payload = Map.of(
            "username", "blocked-user-" + System.nanoTime(),
            "password", "ChangeMe123!",
            "roleCode", "USER"
        );

        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/users"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(response.statusCode()).isEqualTo(HttpStatus.FORBIDDEN.value());
    }

    @Test
    void rootCreatesUserAndAdminUsersCanSeeAllUsers() throws Exception {
        String username = "managed-user-" + System.nanoTime();
        Map<String, Object> payload = Map.of(
            "username", username,
            "displayName", "Managed User",
            "email", username + "@example.test",
            "password", "ChangeMe123!",
            "roleCode", "USER"
        );

        HttpResponse<String> createResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/users"))
                .header("Content-Type", "application/json")
                .header("X-Console-User", "root")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(createResponse.statusCode()).isEqualTo(HttpStatus.CREATED.value());
        Map<String, Object> created = objectMapper.readValue(createResponse.body(), new TypeReference<>() {
        });
        assertThat(created)
            .containsEntry("username", username)
            .containsEntry("displayName", "Managed User")
            .containsEntry("email", username + "@example.test");

        HttpResponse<String> listResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/users"))
                .header("X-Console-User", "root")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(listResponse.statusCode()).isEqualTo(HttpStatus.OK.value());
        List<Map<String, Object>> users = objectMapper.readValue(listResponse.body(), new TypeReference<>() {
        });
        assertThat(users).anySatisfy(row -> assertThat(row).containsEntry("username", username));
    }

    @Test
    void ordinaryUsersOnlySeeTheirOwnProvidersAndModelsWhileAdminSeesAll() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        String alice = "alice-" + suffix;
        String bob = "bob-" + suffix;
        createUserAsRoot(alice, "USER");
        createUserAsRoot(bob, "USER");

        createProviderAs(alice, "Alice Provider " + suffix);
        createProviderAs(bob, "Bob Provider " + suffix);

        createModelAs(alice, "alice-model-" + suffix, "Alice Model Provider " + suffix);
        createModelAs(bob, "bob-model-" + suffix, "Bob Model Provider " + suffix);

        List<Map<String, Object>> aliceProviders = getList("/api/admin/providers", alice);
        assertThat(aliceProviders).anySatisfy(row -> assertThat(row).containsEntry("name", "Alice Provider " + suffix));
        assertThat(aliceProviders).noneSatisfy(row -> assertThat(row).containsEntry("name", "Bob Provider " + suffix));

        List<Map<String, Object>> aliceModels = getList("/api/admin/models", alice);
        assertThat(aliceModels).anySatisfy(row -> assertThat(row).containsEntry("modelCode", "alice-model-" + suffix));
        assertThat(aliceModels).noneSatisfy(row -> assertThat(row).containsEntry("modelCode", "bob-model-" + suffix));

        List<Map<String, Object>> rootProviders = getList("/api/admin/providers", "root");
        assertThat(rootProviders)
            .anySatisfy(row -> assertThat(row).containsEntry("name", "Alice Provider " + suffix))
            .anySatisfy(row -> assertThat(row).containsEntry("name", "Bob Provider " + suffix));

        List<Map<String, Object>> rootModels = getList("/api/admin/models", "root");
        assertThat(rootModels)
            .anySatisfy(row -> assertThat(row).containsEntry("modelCode", "alice-model-" + suffix))
            .anySatisfy(row -> assertThat(row).containsEntry("modelCode", "bob-model-" + suffix));
    }

    @Test
    void createsProviderAndReturnsItInProviderList() throws Exception {
        String providerName = "Provider " + System.nanoTime();
        Map<String, Object> payload = Map.of(
            "name", providerName,
            "providerType", "OPENAI",
            "endpoint", "https://api.openai.com/v1",
            "providerSecret", "sk-test",
            "status", "ENABLED"
        );

        HttpResponse<String> createResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/providers"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(createResponse.statusCode()).isEqualTo(HttpStatus.CREATED.value());
        Map<String, Object> created = objectMapper.readValue(createResponse.body(), new TypeReference<>() {
        });
        assertThat(created).containsEntry("name", providerName);
        assertThat(created).containsEntry("providerType", "OPENAI");
        assertThat(created).containsEntry("endpoint", "https://api.openai.com/v1");
        assertThat(created).containsEntry("status", "ENABLED");

        HttpResponse<String> listResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/providers"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(listResponse.statusCode()).isEqualTo(HttpStatus.OK.value());
        List<Map<String, Object>> providers = objectMapper.readValue(listResponse.body(), new TypeReference<>() {
        });
        assertThat(providers).anySatisfy(row -> assertThat(row).containsEntry("name", providerName));
    }

    @Test
    void createsRequestRuleForModelAndReturnsItInRuleList() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        String modelCode = "model-" + suffix;
        Map<String, Object> modelPayload = Map.of(
            "modelCode", modelCode,
            "displayName", "Model " + suffix,
            "providerName", "Provider " + suffix,
            "providerType", "OPENAI",
            "endpoint", "https://api.openai.com/v1",
            "providerSecret", "sk-test",
            "providerModelCode", "gpt-test",
            "protocolType", "OPENAI_CHAT",
            "supportStream", true
        );

        HttpResponse<String> modelResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/models"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(modelPayload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(modelResponse.statusCode()).isEqualTo(HttpStatus.CREATED.value());

        Map<String, Object> rulePayload = Map.of(
            "modelCode", modelCode,
            "name", "Clamp temperature",
            "targetPath", "/temperature",
            "operation", "CLAMP",
            "valueJson", "{\"min\":0.1,\"max\":0.9}",
            "priority", 10,
            "enabled", true
        );

        HttpResponse<String> createRuleResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/request-rules"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(rulePayload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(createRuleResponse.statusCode()).isEqualTo(HttpStatus.CREATED.value());
        Map<String, Object> createdRule = objectMapper.readValue(createRuleResponse.body(), new TypeReference<>() {
        });
        assertThat(createdRule).containsEntry("modelCode", modelCode);
        assertThat(createdRule).containsEntry("name", "Clamp temperature");
        assertThat(createdRule).containsEntry("targetPath", "/temperature");
        assertThat(createdRule).containsEntry("operation", "CLAMP");
        assertThat(createdRule).containsEntry("enabled", true);

        HttpResponse<String> listRulesResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/request-rules"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(listRulesResponse.statusCode()).isEqualTo(HttpStatus.OK.value());
        List<Map<String, Object>> rules = objectMapper.readValue(listRulesResponse.body(), new TypeReference<>() {
        });
        assertThat(rules).anySatisfy(row -> assertThat(row)
            .containsEntry("modelCode", modelCode)
            .containsEntry("name", "Clamp temperature"));
    }

    @Test
    void returnsRbacOverviewWithRoleAssignments() throws Exception {
        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/rbac"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(response.statusCode()).isEqualTo(HttpStatus.OK.value());
        Map<String, Object> overview = objectMapper.readValue(response.body(), new TypeReference<>() {
        });
        assertThat(overview).containsEntry("totalRoles", 3);
        assertThat(overview).containsEntry("totalAssignments", 2);

        List<Map<String, Object>> roles = (List<Map<String, Object>>) overview.get("roles");
        assertThat(roles).anySatisfy(role -> assertThat(role)
            .containsEntry("code", "ROOT")
            .containsEntry("name", "Root")
            .containsEntry("userCount", 1));
        assertThat(roles).extracting(role -> role.get("code"))
            .contains("ADMIN", "USER");
        assertThat(roles).anySatisfy(role -> assertThat(role)
            .containsEntry("code", "USER")
            .containsEntry("userCount", 1));
    }

    @Test
    void testsProviderModelAvailabilityThroughBackendOnly() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        String modelCode = "probe-model-" + suffix;
        Map<String, Object> modelPayload = Map.of(
            "modelCode", modelCode,
            "displayName", "Probe Model " + suffix,
            "providerName", "Probe Provider " + suffix,
            "providerType", "OPENAI",
            "endpoint", "https://api.openai.com/v1",
            "providerSecret", "sk-test",
            "providerModelCode", "gpt-probe",
            "protocolType", "OPENAI_CHAT",
            "supportStream", true
        );

        HttpResponse<String> modelResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/models"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(modelPayload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(modelResponse.statusCode()).isEqualTo(HttpStatus.CREATED.value());
        Map<String, Object> model = objectMapper.readValue(modelResponse.body(), new TypeReference<>() {
        });
        Number modelId = (Number) model.get("id");

        HttpResponse<String> providersResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/providers"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        List<Map<String, Object>> providers = objectMapper.readValue(providersResponse.body(), new TypeReference<>() {
        });
        Number providerId = providers.stream()
            .filter(provider -> provider.get("name").equals("Probe Provider " + suffix))
            .map(provider -> (Number) provider.get("id"))
            .findFirst()
            .orElseThrow();

        Map<String, Object> testPayload = Map.of(
            "modelId", modelId.longValue(),
            "rawRequestJson", "{\"model\":\"gpt-probe\",\"messages\":[{\"role\":\"user\",\"content\":\"ping\"}],\"max_tokens\":8}"
        );

        HttpResponse<String> testResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/providers/" + providerId + "/test"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(testPayload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(testResponse.statusCode()).isEqualTo(HttpStatus.OK.value());
        Map<String, Object> result = objectMapper.readValue(testResponse.body(), new TypeReference<>() {
        });
        assertThat(result)
            .containsEntry("success", true)
            .containsEntry("stage", "MODEL_INVOCATION")
            .containsEntry("httpStatus", 200)
            .containsEntry("providerModelCode", "gpt-probe");
        assertThat(result.get("message")).isEqualTo("模型调用成功");
        assertThat(result.get("responsePreview")).isEqualTo("pong");
        assertThat((Number) result.get("latencyMs")).isNotNull();
    }

    @Test
    void testsProviderWithRawCustomJsonBodyThroughBackendOnly() throws Exception {
        LAST_PROVIDER_TEST_REQUEST.set(null);
        String suffix = String.valueOf(System.nanoTime());
        String modelCode = "custom-probe-model-" + suffix;
        Map<String, Object> modelPayload = Map.of(
            "modelCode", modelCode,
            "displayName", "Custom Probe Model " + suffix,
            "providerName", "Custom Probe Provider " + suffix,
            "providerType", "CUSTOM_HTTP",
            "endpoint", "https://provider.example/invoke",
            "providerSecret", "custom-secret",
            "providerModelCode", "custom-upstream",
            "protocolType", "CUSTOM_HTTP",
            "supportStream", false
        );

        HttpResponse<String> modelResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/models"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(modelPayload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(modelResponse.statusCode()).isEqualTo(HttpStatus.CREATED.value());
        Map<String, Object> model = objectMapper.readValue(modelResponse.body(), new TypeReference<>() {
        });
        Number modelId = (Number) model.get("id");

        HttpResponse<String> providersResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/providers"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        List<Map<String, Object>> providers = objectMapper.readValue(providersResponse.body(), new TypeReference<>() {
        });
        Number providerId = providers.stream()
            .filter(provider -> provider.get("name").equals("Custom Probe Provider " + suffix))
            .map(provider -> (Number) provider.get("id"))
            .findFirst()
            .orElseThrow();

        String rawRequestJson = "{\"input\":\"hello\",\"options\":{\"temperature\":0.2},\"metadata\":{\"trace\":\"probe\"}}";
        Map<String, Object> testPayload = Map.of(
            "modelId", modelId.longValue(),
            "rawRequestJson", rawRequestJson
        );

        HttpResponse<String> testResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/providers/" + providerId + "/test"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(testPayload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(testResponse.statusCode()).isEqualTo(HttpStatus.OK.value());
        Map<String, Object> result = objectMapper.readValue(testResponse.body(), new TypeReference<>() {
        });
        assertThat(result)
            .containsEntry("success", true)
            .containsEntry("stage", "MODEL_INVOCATION")
            .containsEntry("providerModelCode", "custom-upstream");

        ModelHttpRequest upstreamRequest = LAST_PROVIDER_TEST_REQUEST.get();
        assertThat(upstreamRequest).isNotNull();
        assertThat(upstreamRequest.url()).isEqualTo("https://provider.example/invoke");
        assertThat(objectMapper.readTree(upstreamRequest.body())).isEqualTo(objectMapper.readTree(rawRequestJson));
        assertThat(upstreamRequest.headers()).containsEntry("Authorization", "Bearer custom-secret");
    }

    @Test
    void createsJwtApiKeyAndAllowsRepeatedSecretLookup() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        String username = "key-owner-" + suffix;
        createUserAsRoot(username, "USER");
        createModelAs(username, "key-model-" + suffix, "Key Provider " + suffix);

        Map<String, Object> payload = Map.of(
            "name", "Primary Key " + suffix,
            "modelCodes", List.of("key-model-" + suffix),
            "expiresAt", "2030-01-01T00:00:00Z"
        );

        HttpResponse<String> createResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/api-keys"))
                .header("Content-Type", "application/json")
                .header("X-Console-User", username)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(createResponse.statusCode()).isEqualTo(HttpStatus.CREATED.value());
        Map<String, Object> created = objectMapper.readValue(createResponse.body(), new TypeReference<>() {
        });
        assertThat(created)
            .containsEntry("name", "Primary Key " + suffix)
            .containsEntry("ownerUsername", username)
            .containsEntry("status", "ENABLED");
        assertThat((String) created.get("token")).contains(".");
        assertThat((String) created.get("keyPrefix")).startsWith("llmp_");
        Number apiKeyId = (Number) created.get("id");

        List<Map<String, Object>> list = getList("/api/admin/api-keys", username);
        assertThat(list).anySatisfy(row -> {
            assertThat(row).containsEntry("name", "Primary Key " + suffix);
            assertThat(row).doesNotContainKey("token");
        });

        HttpResponse<String> secretResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/api-keys/" + apiKeyId + "/secret"))
                .header("X-Console-User", username)
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );

        assertThat(secretResponse.statusCode()).isEqualTo(HttpStatus.OK.value());
        Map<String, Object> secret = objectMapper.readValue(secretResponse.body(), new TypeReference<>() {
        });
        assertThat(secret.get("token")).isEqualTo(created.get("token"));

        String[] jwtParts = ((String) secret.get("token")).split("\\.");
        assertThat(jwtParts).hasSize(3);
        Map<String, Object> claims = objectMapper.readValue(
            java.util.Base64.getUrlDecoder().decode(jwtParts[1]),
            new TypeReference<>() {
            }
        );
        assertThat(claims)
            .containsEntry("username", username)
            .containsEntry("name", "Primary Key " + suffix);
        assertThat(claims.get("scope")).asList().contains("key-model-" + suffix);
    }

    @Test
    void apiKeyVisibilityFollowsUserOwnershipAndAdminScope() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        String alice = "key-alice-" + suffix;
        String bob = "key-bob-" + suffix;
        createUserAsRoot(alice, "USER");
        createUserAsRoot(bob, "USER");
        createModelAs(alice, "alice-key-model-" + suffix, "Alice Key Provider " + suffix);
        createModelAs(bob, "bob-key-model-" + suffix, "Bob Key Provider " + suffix);

        Map<String, Object> aliceKey = createApiKeyAs(alice, "Alice Key " + suffix, List.of("alice-key-model-" + suffix));
        Map<String, Object> bobKey = createApiKeyAs(bob, "Bob Key " + suffix, List.of("bob-key-model-" + suffix));

        List<Map<String, Object>> aliceKeys = getList("/api/admin/api-keys", alice);
        assertThat(aliceKeys).anySatisfy(row -> assertThat(row).containsEntry("name", "Alice Key " + suffix));
        assertThat(aliceKeys).noneSatisfy(row -> assertThat(row).containsEntry("name", "Bob Key " + suffix));

        List<Map<String, Object>> rootKeys = getList("/api/admin/api-keys", "root");
        assertThat(rootKeys)
            .anySatisfy(row -> assertThat(row).containsEntry("name", "Alice Key " + suffix))
            .anySatisfy(row -> assertThat(row).containsEntry("name", "Bob Key " + suffix));

        HttpResponse<String> forbiddenSecret = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/api-keys/" + ((Number) bobKey.get("id")).longValue() + "/secret"))
                .header("X-Console-User", alice)
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(forbiddenSecret.statusCode()).isEqualTo(HttpStatus.FORBIDDEN.value());

        HttpResponse<String> rootSecret = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/api-keys/" + ((Number) aliceKey.get("id")).longValue() + "/secret"))
                .header("X-Console-User", "root")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(rootSecret.statusCode()).isEqualTo(HttpStatus.OK.value());
    }

    private void createUserAsRoot(String username, String roleCode) throws Exception {
        Map<String, Object> payload = Map.of(
            "username", username,
            "displayName", username,
            "email", username + "@example.test",
            "password", "ChangeMe123!",
            "roleCode", roleCode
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

    private void createProviderAs(String username, String providerName) throws Exception {
        Map<String, Object> payload = Map.of(
            "name", providerName,
            "providerType", "OPENAI",
            "endpoint", "https://api.openai.com/v1",
            "providerSecret", "sk-test",
            "status", "ENABLED"
        );

        HttpResponse<String> response = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/providers"))
                .header("Content-Type", "application/json")
                .header("X-Console-User", username)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(response.statusCode()).isEqualTo(HttpStatus.CREATED.value());
    }

    private void createModelAs(String username, String modelCode, String providerName) throws Exception {
        Map<String, Object> payload = Map.of(
            "modelCode", modelCode,
            "displayName", modelCode,
            "providerName", providerName,
            "providerType", "OPENAI",
            "endpoint", "https://api.openai.com/v1",
            "providerSecret", "sk-test",
            "providerModelCode", "gpt-test",
            "protocolType", "OPENAI_CHAT",
            "supportStream", true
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

    private Map<String, Object> createApiKeyAs(String username, String name, List<String> modelCodes) throws Exception {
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
        return objectMapper.readValue(response.body(), new TypeReference<>() {
        });
    }

    private List<Map<String, Object>> getList(String path, String username) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        if (username != null) {
            builder.header("X-Console-User", username);
        }
        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(HttpStatus.OK.value());
        return objectMapper.readValue(response.body(), new TypeReference<>() {
        });
    }

    @TestConfiguration
    static class ProviderTestConfiguration {
        @Bean
        @Primary
        ModelHttpClient providerTestModelHttpClient() {
            return new ModelHttpClient() {
                @Override
                public ModelHttpResponse execute(ModelHttpRequest request) {
                    LAST_PROVIDER_TEST_REQUEST.set(request);
                    return new ModelHttpResponse(
                        200,
                        Map.of("content-type", List.of("application/json")),
                        "{\"choices\":[{\"message\":{\"content\":\"pong\"}}]}".getBytes(),
                        Duration.ofMillis(123)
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
            };
        }
    }
}
