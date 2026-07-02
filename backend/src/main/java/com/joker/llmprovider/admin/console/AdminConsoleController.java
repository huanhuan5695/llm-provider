package com.joker.llmprovider.admin.console;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminConsoleController {
    private final AdminConsoleService service;

    public AdminConsoleController(AdminConsoleService service) {
        this.service = service;
    }

    @GetMapping("/console/dashboard")
    public AdminConsoleService.DashboardResponse dashboard() {
        return service.dashboard();
    }

    @GetMapping("/me")
    public AdminConsoleService.MeResponse me() {
        return service.me();
    }

    @GetMapping("/models")
    public List<ConsoleMapper.ModelRow> models() {
        return service.models();
    }

    @PostMapping("/models")
    @ResponseStatus(HttpStatus.CREATED)
    public ConsoleMapper.ModelRow createModel(@Valid @RequestBody AdminConsoleService.CreateModelRequest request) {
        return service.createModel(request);
    }

    @GetMapping("/providers")
    public List<ConsoleMapper.ProviderRow> providers() {
        return service.providers();
    }

    @PostMapping("/providers")
    @ResponseStatus(HttpStatus.CREATED)
    public ConsoleMapper.ProviderRow createProvider(@Valid @RequestBody AdminConsoleService.CreateProviderRequest request) {
        return service.createProvider(request);
    }

    @PostMapping("/providers/{providerId}/test")
    public AdminConsoleService.ProviderTestResponse testProvider(
        @org.springframework.web.bind.annotation.PathVariable Long providerId,
        @Valid @RequestBody AdminConsoleService.ProviderTestRequest request
    ) {
        return service.testProvider(providerId, request);
    }

    @GetMapping("/providers/{providerId}/models")
    public List<ConsoleMapper.ModelOptionRow> providerModels(@org.springframework.web.bind.annotation.PathVariable Long providerId) {
        return service.providerModels(providerId);
    }

    @GetMapping("/users")
    public List<ConsoleMapper.UserRow> users() {
        return service.users();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public ConsoleMapper.UserRow createUser(@Valid @RequestBody AdminConsoleService.CreateUserRequest request) {
        return service.createUser(request);
    }

    @GetMapping("/rbac")
    public AdminConsoleService.RbacOverviewResponse rbac() {
        return service.rbac();
    }

    @GetMapping("/api-keys")
    public List<ConsoleMapper.ApiKeyRow> apiKeys() {
        return service.apiKeys();
    }

    @PostMapping("/api-keys")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminConsoleService.CreateApiKeyResponse createApiKey(@Valid @RequestBody AdminConsoleService.CreateApiKeyRequest request) {
        return service.createApiKey(request);
    }

    @GetMapping("/api-keys/{apiKeyId}/secret")
    public AdminConsoleService.ApiKeySecretResponse apiKeySecret(@org.springframework.web.bind.annotation.PathVariable Long apiKeyId) {
        return service.apiKeySecret(apiKeyId);
    }

    @PatchMapping("/api-keys/{apiKeyId}/status")
    public ConsoleMapper.ApiKeyRow updateApiKeyStatus(
        @org.springframework.web.bind.annotation.PathVariable Long apiKeyId,
        @Valid @RequestBody AdminConsoleService.UpdateApiKeyStatusRequest request
    ) {
        return service.updateApiKeyStatus(apiKeyId, request);
    }

    @GetMapping("/rules/summary")
    public AdminConsoleService.RuleSummaryResponse rules() {
        return service.rules();
    }

    @GetMapping("/request-rules")
    public List<ConsoleMapper.RequestRuleRow> requestRules() {
        return service.requestRules();
    }

    @PostMapping("/request-rules")
    @ResponseStatus(HttpStatus.CREATED)
    public ConsoleMapper.RequestRuleRow createRequestRule(@Valid @RequestBody AdminConsoleService.CreateRequestRuleRequest request) {
        return service.createRequestRule(request);
    }

    @GetMapping("/invocation-logs")
    public List<ConsoleMapper.InvocationLogRow> logs() {
        return service.logs();
    }
}
