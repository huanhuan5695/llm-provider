package com.joker.llmprovider.admin.console;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.joker.llmprovider.core.http.ModelHttpClient;
import com.joker.llmprovider.core.http.ModelHttpRequest;
import com.joker.llmprovider.core.http.ModelHttpResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Validated
public class AdminConsoleService {
    private final ConsoleMapper mapper;
    private final ModelHttpClient modelHttpClient;
    private final ConsoleCurrentUserService currentUserService;
    private final PasswordEncoder passwordEncoder;
    private final ApiKeyTokenService apiKeyTokenService;
    private final ObjectMapper objectMapper;
    private final SecureRandom secureRandom = new SecureRandom();

    public AdminConsoleService(
        ConsoleMapper mapper,
        ModelHttpClient modelHttpClient,
        ConsoleCurrentUserService currentUserService,
        PasswordEncoder passwordEncoder,
        ApiKeyTokenService apiKeyTokenService
    ) {
        this.mapper = mapper;
        this.modelHttpClient = modelHttpClient;
        this.currentUserService = currentUserService;
        this.passwordEncoder = passwordEncoder;
        this.apiKeyTokenService = apiKeyTokenService;
        this.objectMapper = new ObjectMapper();
    }

    public MeResponse me() {
        ConsoleUser currentUser = currentUserService.current();
        return new MeResponse(
            currentUser.id(),
            currentUser.username(),
            currentUser.displayName(),
            currentUser.email(),
            currentUser.root(),
            currentUser.roles(),
            currentUser.admin()
        );
    }

    public DashboardResponse dashboard() {
        long requestsToday = mapper.countRequestsToday();
        long successToday = mapper.countSuccessToday();
        long totalTokens = mapper.sumTokensToday();
        long avgLatency = mapper.avgLatencyToday();
        double successRate = requestsToday == 0 ? 0 : (successToday * 100.0 / requestsToday);

        return new DashboardResponse(
            new MetricsResponse(requestsToday, successRate, avgLatency, totalTokens),
            models(),
            providers(),
            new RuleSummaryResponse(mapper.countRequestRules(), mapper.countResponseRules(), mapper.countUsageRules()),
            mapper.listLogs()
        );
    }

    public List<ConsoleMapper.ModelRow> models() {
        ConsoleUser currentUser = currentUserService.current();
        return currentUser.admin() ? mapper.listModels() : mapper.listModelsByOwner(currentUser.id());
    }

    public List<ConsoleMapper.ProviderRow> providers() {
        ConsoleUser currentUser = currentUserService.current();
        return currentUser.admin() ? mapper.listProviders() : mapper.listProvidersByOwner(currentUser.id());
    }

    @Transactional
    public ConsoleMapper.ProviderRow createProvider(@Valid CreateProviderRequest request) {
        Long ownerUserId = currentUserService.current().id();

        ConsoleMapper.ProviderInsert provider = new ConsoleMapper.ProviderInsert();
        provider.setOwnerUserId(ownerUserId);
        provider.setName(request.name());
        provider.setProviderType(request.providerType());
        provider.setEndpoint(request.endpoint());
        provider.setEncryptedSecret(request.providerSecret());
        provider.setStatus(normalizeStatus(request.status()));
        provider.setNow(Instant.now());
        mapper.insertProvider(provider);

        return mapper.listProviders().stream()
            .filter(row -> row.id().equals(provider.getId()))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("created provider cannot be loaded"));
    }

    public List<ConsoleMapper.UserRow> users() {
        ConsoleUser currentUser = currentUserService.current();
        return currentUser.admin() ? mapper.listUsers() : mapper.listUserById(currentUser.id());
    }

    public RbacOverviewResponse rbac() {
        List<ConsoleMapper.RbacRoleRow> roles = mapper.listRbacRoles();
        long totalAssignments = roles.stream().mapToLong(ConsoleMapper.RbacRoleRow::userCount).sum();
        return new RbacOverviewResponse(roles.size(), totalAssignments, roles);
    }

    public List<ConsoleMapper.ModelOptionRow> providerModels(Long providerId) {
        ConsoleUser currentUser = currentUserService.current();
        return currentUser.admin()
            ? mapper.listProviderModels(providerId)
            : mapper.listProviderModelsByOwner(providerId, currentUser.id());
    }

    public ProviderTestResponse testProvider(Long providerId, @Valid ProviderTestRequest request) {
        ConsoleUser currentUser = currentUserService.current();
        if (!currentUser.admin() && mapper.countProviderByOwner(providerId, currentUser.id()) == 0) {
            return ProviderTestResponse.failed("AUTHORIZATION", null, 0, "无权测试该供应商", "PROVIDER_FORBIDDEN", null, null);
        }

        ConsoleMapper.ProviderSecretRow provider = mapper.findProviderSecret(providerId);
        if (provider == null) {
            return ProviderTestResponse.failed("VALIDATION", null, 0, "供应商不存在", "PROVIDER_NOT_FOUND", null, null);
        }

        ConsoleMapper.ModelProbeRow model = mapper.findModelProbe(request.modelId());
        if (model == null || !model.providerId().equals(providerId)) {
            return ProviderTestResponse.failed("VALIDATION", null, 0, "模型不属于该供应商", "MODEL_NOT_IN_PROVIDER", null, null);
        }

        if (!"OPENAI_CHAT".equals(model.protocolType()) && !"CUSTOM_HTTP".equals(model.protocolType())) {
            return ProviderTestResponse.failed(
                "UNSUPPORTED_PROTOCOL",
                null,
                0,
                "当前仅支持 OpenAI Chat 和 Custom HTTP 协议自动测试",
                "UNSUPPORTED_PROTOCOL",
                model.providerModelCode(),
                null
            );
        }

        try {
            byte[] body = rawRequestBody(request);
            ModelHttpResponse response = modelHttpClient.execute(new ModelHttpRequest(
                providerTestUrl(provider.endpoint(), model.protocolType()),
                "POST",
                authHeaders(provider.encryptedSecret()),
                body,
                Duration.ofSeconds(10),
                Duration.ofSeconds(30),
                Duration.ofSeconds(10)
            ));

            long latencyMs = response.providerLatency() == null ? 0 : response.providerLatency().toMillis();
            String responseBody = new String(response.body(), StandardCharsets.UTF_8);
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return new ProviderTestResponse(
                    true,
                    "MODEL_INVOCATION",
                    response.statusCode(),
                    latencyMs,
                    "模型调用成功",
                    null,
                    model.providerModelCode(),
                    responsePreview(responseBody)
                );
            }

            return ProviderTestResponse.failed(
                response.statusCode() == 401 || response.statusCode() == 403 ? "AUTH" : "MODEL_INVOCATION",
                response.statusCode(),
                latencyMs,
                "模型调用失败",
                "PROVIDER_HTTP_" + response.statusCode(),
                model.providerModelCode(),
                truncate(responseBody)
            );
        } catch (IllegalArgumentException e) {
            return ProviderTestResponse.failed(
                "VALIDATION",
                null,
                0,
                e.getMessage(),
                "INVALID_REQUEST_JSON",
                model.providerModelCode(),
                null
            );
        } catch (Exception e) {
            return ProviderTestResponse.failed(
                "NETWORK",
                null,
                0,
                "供应商连接失败",
                e instanceof com.joker.llmprovider.core.http.ModelHttpException modelHttpException
                    ? modelHttpException.code()
                    : "PROVIDER_TEST_FAILED",
                model.providerModelCode(),
                e.getMessage()
            );
        }
    }

    public List<ConsoleMapper.ApiKeyRow> apiKeys() {
        ConsoleUser currentUser = currentUserService.current();
        return currentUser.admin() ? mapper.listApiKeys() : mapper.listApiKeysByOwner(currentUser.id());
    }

    public RuleSummaryResponse rules() {
        return new RuleSummaryResponse(mapper.countRequestRules(), mapper.countResponseRules(), mapper.countUsageRules());
    }

    public List<ConsoleMapper.RequestRuleRow> requestRules() {
        return mapper.listRequestRules();
    }

    public List<ConsoleMapper.InvocationLogRow> logs() {
        return mapper.listLogs();
    }

    @Transactional
    public ConsoleMapper.RequestRuleRow createRequestRule(@Valid CreateRequestRuleRequest request) {
        ConsoleUser currentUser = currentUserService.current();
        Long modelId = currentUser.admin()
            ? mapper.findModelIdByCode(request.modelCode())
            : mapper.findModelIdByCodeForOwner(request.modelCode(), currentUser.id());
        if (modelId == null) {
            throw new IllegalArgumentException("model does not exist: " + request.modelCode());
        }

        ConsoleMapper.RequestRuleInsert rule = new ConsoleMapper.RequestRuleInsert();
        rule.setModelId(modelId);
        rule.setProtocolType(request.protocolType());
        rule.setName(request.name());
        rule.setTargetPath(request.targetPath());
        rule.setOperation(request.operation());
        rule.setValueJson(request.valueJson());
        rule.setPriority(request.priority());
        rule.setEnabled(request.enabled());
        rule.setNow(Instant.now());
        mapper.insertRequestRule(rule);

        return mapper.listRequestRules().stream()
            .filter(row -> row.id().equals(rule.getId()))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("created request rule cannot be loaded"));
    }

    @Transactional
    public ConsoleMapper.ModelRow createModel(@Valid CreateModelRequest request) {
        ConsoleUser currentUser = currentUserService.current();
        Long ownerUserId = currentUser.id();

        Long providerId = currentUser.admin()
            ? mapper.findProviderIdByName(request.providerName())
            : mapper.findProviderIdByNameForOwner(request.providerName(), ownerUserId);
        if (providerId == null) {
            ConsoleMapper.ProviderInsert provider = new ConsoleMapper.ProviderInsert();
            provider.setOwnerUserId(ownerUserId);
            provider.setName(request.providerName());
            provider.setProviderType(request.providerType());
            provider.setEndpoint(request.endpoint());
            provider.setEncryptedSecret(request.providerSecret());
            provider.setStatus("ENABLED");
            provider.setNow(Instant.now());
            mapper.insertProvider(provider);
            providerId = provider.getId();
        }

        ConsoleMapper.ModelInsert model = new ConsoleMapper.ModelInsert();
        model.setProviderId(providerId);
        model.setOwnerUserId(ownerUserId);
        model.setModelCode(request.modelCode());
        model.setProviderModelCode(request.providerModelCode());
        model.setDisplayName(request.displayName().isBlank() ? request.modelCode() : request.displayName());
        model.setProtocolType(request.protocolType());
        model.setSupportStream(request.supportStream());
        model.setStatus("ENABLED");
        model.setNow(Instant.now());
        mapper.insertModel(model);

        return mapper.listModels().stream()
            .filter(row -> row.id().equals(model.getId()))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("created model cannot be loaded"));
    }

    @Transactional
    public ConsoleMapper.UserRow createUser(@Valid CreateUserRequest request) {
        ConsoleUser currentUser = currentUserService.current();
        requireAdmin(currentUser);

        String roleCode = normalizeRoleCode(request.roleCode());
        if ("ROOT".equals(roleCode) && !currentUser.root()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "only root can create root users");
        }

        Long roleId = mapper.findRoleIdByCode(roleCode);
        if (roleId == null) {
            throw new IllegalArgumentException("role does not exist: " + roleCode);
        }

        ConsoleMapper.UserInsert user = new ConsoleMapper.UserInsert();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(blankToNull(request.displayName()));
        user.setEmail(blankToNull(request.email()));
        user.setStatus(normalizeStatus(request.status()));
        user.setNow(Instant.now());
        mapper.insertUser(user);
        mapper.insertUserRole(user.getId(), roleId);

        return mapper.listUserById(user.getId()).stream()
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("created user cannot be loaded"));
    }

    @Transactional
    public CreateApiKeyResponse createApiKey(@Valid CreateApiKeyRequest request) {
        ConsoleUser currentUser = currentUserService.current();
        Instant now = Instant.now();
        Instant expiresAt = parseInstant(request.expiresAt());
        List<String> modelCodes = request.modelCodes() == null ? List.of() : request.modelCodes();
        List<Long> modelIds = resolveModelScopeIds(currentUser, modelCodes);

        String jwtId = UUID.randomUUID().toString();
        String token = apiKeyTokenService.issue(jwtId, currentUser, request.name(), modelCodes, now, expiresAt);
        apiKeyTokenService.verify(token);

        ConsoleMapper.ApiKeyInsert apiKey = new ConsoleMapper.ApiKeyInsert();
        apiKey.setOwnerUserId(currentUser.id());
        apiKey.setName(request.name());
        apiKey.setKeyPrefix(generateKeyPrefix());
        apiKey.setJwtId(jwtId);
        apiKey.setTokenCiphertext(apiKeyTokenService.encrypt(token));
        apiKey.setStatus(normalizeStatus(request.status()));
        apiKey.setExpiresAt(expiresAt);
        apiKey.setNow(now);
        mapper.insertApiKey(apiKey);
        for (Long modelId : modelIds) {
            mapper.insertApiKeyModelScope(apiKey.getId(), modelId);
        }

        return new CreateApiKeyResponse(
            apiKey.getId(),
            apiKey.getName(),
            apiKey.getKeyPrefix(),
            apiKey.getStatus(),
            now,
            expiresAt,
            currentUser.username(),
            modelCodes,
            token
        );
    }

    public ApiKeySecretResponse apiKeySecret(Long apiKeyId) {
        ConsoleMapper.ApiKeySecretRow apiKey = mapper.findApiKeySecret(apiKeyId);
        if (apiKey == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "api key not found");
        }
        ConsoleUser currentUser = currentUserService.current();
        if (!currentUser.admin() && !apiKey.ownerUserId().equals(currentUser.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "api key access denied");
        }
        String token = apiKeyTokenService.decrypt(apiKey.tokenCiphertext());
        apiKeyTokenService.verify(token);
        return new ApiKeySecretResponse(
            apiKey.id(),
            apiKey.name(),
            apiKey.keyPrefix(),
            apiKey.status(),
            apiKey.expiresAt(),
            mapper.listApiKeyModelCodes(apiKey.id()),
            token
        );
    }

    @Transactional
    public ConsoleMapper.ApiKeyRow updateApiKeyStatus(Long apiKeyId, @Valid UpdateApiKeyStatusRequest request) {
        ConsoleMapper.ApiKeySecretRow apiKey = mapper.findApiKeySecret(apiKeyId);
        if (apiKey == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "api key not found");
        }
        ConsoleUser currentUser = currentUserService.current();
        if (!currentUser.admin() && !apiKey.ownerUserId().equals(currentUser.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "api key access denied");
        }
        mapper.updateApiKeyStatus(apiKeyId, normalizeStatus(request.status()));
        return apiKeys().stream()
            .filter(row -> row.id().equals(apiKeyId))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("updated api key cannot be loaded"));
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return "ENABLED";
        }
        return status;
    }

    private void requireAdmin(ConsoleUser currentUser) {
        if (!currentUser.admin()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "admin role is required");
        }
    }

    private String normalizeRoleCode(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            return "USER";
        }
        String normalized = roleCode.trim().toUpperCase();
        if (!List.of("ROOT", "ADMIN", "USER").contains(normalized)) {
            throw new IllegalArgumentException("unsupported role: " + roleCode);
        }
        return normalized;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private Instant parseInstant(String value) {
        return value == null || value.isBlank() ? null : Instant.parse(value);
    }

    private List<Long> resolveModelScopeIds(ConsoleUser currentUser, List<String> modelCodes) {
        List<Long> modelIds = new ArrayList<>();
        for (String modelCode : modelCodes) {
            Long modelId = currentUser.admin()
                ? mapper.findModelIdByCode(modelCode)
                : mapper.findModelIdByCodeForOwner(modelCode, currentUser.id());
            if (modelId == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "model does not exist or is not owned by current user: " + modelCode);
            }
            modelIds.add(modelId);
        }
        return modelIds;
    }

    private String generateKeyPrefix() {
        byte[] bytes = new byte[9];
        secureRandom.nextBytes(bytes);
        return "llmp_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private Map<String, String> authHeaders(String providerSecret) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        if (providerSecret != null && !providerSecret.isBlank()) {
            headers.put("Authorization", "Bearer " + providerSecret);
        }
        return headers;
    }

    private String chatCompletionsUrl(String endpoint) {
        String normalized = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        return normalized.endsWith("/chat/completions") ? normalized : normalized + "/chat/completions";
    }

    private String providerTestUrl(String endpoint, String protocolType) {
        if ("CUSTOM_HTTP".equals(protocolType)) {
            return endpoint;
        }
        return chatCompletionsUrl(endpoint);
    }

    private byte[] rawRequestBody(ProviderTestRequest request) {
        String rawRequestJson = request.rawRequestJson();
        if ((rawRequestJson == null || rawRequestJson.isBlank()) && request.prompt() != null && !request.prompt().isBlank()) {
            rawRequestJson = request.prompt();
        }
        if (rawRequestJson == null || rawRequestJson.isBlank()) {
            throw new IllegalArgumentException("请求 JSON 不能为空");
        }
        try {
            objectMapper.readTree(rawRequestJson);
        } catch (Exception e) {
            throw new IllegalArgumentException("请求 JSON 格式不正确");
        }
        return rawRequestJson.getBytes(StandardCharsets.UTF_8);
    }

    private String responsePreview(String body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (!content.isBlank()) {
                return truncate(content);
            }
        } catch (Exception ignored) {
            // Fall back to raw response preview below.
        }
        return truncate(body);
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= 500 ? value : value.substring(0, 500);
    }

    public record CreateProviderRequest(
        @NotBlank String name,
        @NotBlank String providerType,
        @NotBlank String endpoint,
        String providerSecret,
        String status
    ) {
    }

    public record CreateUserRequest(
        @NotBlank String username,
        String displayName,
        String email,
        @NotBlank String password,
        String roleCode,
        String status
    ) {
    }

    public record CreateApiKeyRequest(
        @NotBlank String name,
        List<String> modelCodes,
        String expiresAt,
        String status
    ) {
    }

    public record UpdateApiKeyStatusRequest(@NotBlank String status) {
    }

    public record CreateApiKeyResponse(
        Long id,
        String name,
        String keyPrefix,
        String status,
        Instant createdAt,
        Instant expiresAt,
        String ownerUsername,
        List<String> modelCodes,
        String token
    ) {
    }

    public record ApiKeySecretResponse(
        Long id,
        String name,
        String keyPrefix,
        String status,
        Instant expiresAt,
        List<String> modelCodes,
        String token
    ) {
    }

    public record CreateRequestRuleRequest(
        @NotBlank String modelCode,
        String protocolType,
        @NotBlank String name,
        @NotBlank String targetPath,
        @NotBlank String operation,
        String valueJson,
        int priority,
        boolean enabled
    ) {
    }

    public record ProviderTestRequest(
        @NotNull Long modelId,
        String rawRequestJson,
        String prompt
    ) {
        public ProviderTestRequest(Long modelId, String rawRequestJson) {
            this(modelId, rawRequestJson, null);
        }
    }

    public record ProviderTestResponse(
        boolean success,
        String stage,
        Integer httpStatus,
        long latencyMs,
        String message,
        String errorCode,
        String providerModelCode,
        String responsePreview
    ) {
        static ProviderTestResponse failed(
            String stage,
            Integer httpStatus,
            long latencyMs,
            String message,
            String errorCode,
            String providerModelCode,
            String responsePreview
        ) {
            return new ProviderTestResponse(false, stage, httpStatus, latencyMs, message, errorCode, providerModelCode, responsePreview);
        }
    }

    public record CreateModelRequest(
        @NotBlank String modelCode,
        @NotBlank String displayName,
        @NotBlank String providerName,
        @NotBlank String providerType,
        @NotBlank String endpoint,
        String providerSecret,
        @NotBlank String providerModelCode,
        @NotBlank String protocolType,
        boolean supportStream
    ) {
    }

    public record DashboardResponse(
        MetricsResponse metrics,
        List<ConsoleMapper.ModelRow> models,
        List<ConsoleMapper.ProviderRow> providers,
        RuleSummaryResponse rules,
        List<ConsoleMapper.InvocationLogRow> logs
    ) {
    }

    public record MetricsResponse(long requestsToday, double successRate, long avgLatencyMs, long totalTokens) {
    }

    public record RuleSummaryResponse(long requestRules, long responseRules, long usageExtractors) {
    }

    public record RbacOverviewResponse(
        long totalRoles,
        long totalAssignments,
        List<ConsoleMapper.RbacRoleRow> roles
    ) {
    }

    public record MeResponse(
        Long id,
        String username,
        String displayName,
        String email,
        boolean root,
        List<String> roles,
        boolean admin
    ) {
    }
}
