package com.joker.llmprovider.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.joker.llmprovider.admin.console.ApiKeyTokenService;
import com.joker.llmprovider.core.http.ModelHttpClient;
import com.joker.llmprovider.core.http.ModelHttpException;
import com.joker.llmprovider.core.http.ModelHttpRequest;
import com.joker.llmprovider.core.http.ModelHttpResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class GatewayService {
    private final GatewayMapper mapper;
    private final ApiKeyTokenService apiKeyTokenService;
    private final ModelHttpClient modelHttpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public GatewayService(
        GatewayMapper mapper,
        ApiKeyTokenService apiKeyTokenService,
        ModelHttpClient modelHttpClient
    ) {
        this.mapper = mapper;
        this.apiKeyTokenService = apiKeyTokenService;
        this.modelHttpClient = modelHttpClient;
    }

    public GatewayResponse chatCompletions(String authorization, byte[] requestBody) {
        Instant requestStartedAt = Instant.now();
        long startedNanos = System.nanoTime();
        AuthenticatedApiKey apiKey = authenticate(authorization);
        ObjectNode body = readRequestBody(requestBody);
        String modelCode = requireModelCode(body);
        GatewayMapper.GatewayModelRouteRow route = findAuthorizedRoute(apiKey, modelCode);
        body.put("model", route.providerModelCode());

        Instant providerStartedAt = Instant.now();
        try {
            ModelHttpResponse response = modelHttpClient.execute(new ModelHttpRequest(
                providerUrl(route),
                "POST",
                providerHeaders(route.providerSecret()),
                objectMapper.writeValueAsBytes(body),
                Duration.ofSeconds(10),
                Duration.ofSeconds(60),
                Duration.ofSeconds(10)
            ));
            Instant providerEndedAt = Instant.now();
            Instant responseEndedAt = Instant.now();
            boolean success = response.statusCode() >= 200 && response.statusCode() < 300;
            writeLog(
                apiKey,
                route,
                requestStartedAt,
                providerStartedAt,
                providerEndedAt,
                responseEndedAt,
                response.providerLatency() == null ? null : response.providerLatency().toMillis(),
                Duration.ofNanos(System.nanoTime() - startedNanos).toMillis(),
                response.statusCode(),
                "HTTP_" + response.statusCode(),
                success ? "SUCCESS" : "FAILED",
                success ? null : "PROVIDER_HTTP_" + response.statusCode(),
                success ? null : truncate(new String(response.body(), StandardCharsets.UTF_8))
            );
            mapper.updateApiKeyLastUsedAt(apiKey.id(), responseEndedAt);
            return new GatewayResponse(response.statusCode(), response.headers(), response.body());
        } catch (ModelHttpException e) {
            Instant endedAt = Instant.now();
            writeLog(
                apiKey,
                route,
                requestStartedAt,
                providerStartedAt,
                endedAt,
                endedAt,
                null,
                Duration.ofNanos(System.nanoTime() - startedNanos).toMillis(),
                HttpStatus.BAD_GATEWAY.value(),
                "NETWORK_ERROR",
                "FAILED",
                e.code(),
                truncate(e.getMessage())
            );
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "provider call failed");
        } catch (Exception e) {
            Instant endedAt = Instant.now();
            writeLog(
                apiKey,
                route,
                requestStartedAt,
                providerStartedAt,
                endedAt,
                endedAt,
                null,
                Duration.ofNanos(System.nanoTime() - startedNanos).toMillis(),
                HttpStatus.BAD_GATEWAY.value(),
                "GATEWAY_ERROR",
                "FAILED",
                "GATEWAY_FORWARD_FAILED",
                truncate(e.getMessage())
            );
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "gateway forward failed");
        }
    }

    private AuthenticatedApiKey authenticate(String authorization) {
        String token = bearerToken(authorization);
        Map<String, Object> claims;
        try {
            claims = apiKeyTokenService.verify(token);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid api key");
        }

        String jwtId = stringClaim(claims, "jti");
        Long subject = longClaim(claims, "sub");
        if (jwtId == null || subject == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid api key claims");
        }
        assertNotExpired(claims);

        GatewayMapper.GatewayApiKeyRow row = mapper.findApiKeyByJwtId(jwtId);
        if (row == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "api key not found");
        }
        if (!subject.equals(row.ownerUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "api key subject mismatch");
        }
        if (!"ENABLED".equals(row.status())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "api key is disabled");
        }
        if (row.expiresAt() != null && !row.expiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "api key is expired");
        }
        if (!token.equals(apiKeyTokenService.decrypt(row.tokenCiphertext()))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "api key mismatch");
        }
        return new AuthenticatedApiKey(row.id(), row.ownerUserId());
    }

    private String bearerToken(String authorization) {
        if (authorization == null || authorization.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "missing bearer token");
        }
        String prefix = "Bearer ";
        if (!authorization.regionMatches(true, 0, prefix, 0, prefix.length())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "missing bearer token");
        }
        String token = authorization.substring(prefix.length()).trim();
        if (token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "missing bearer token");
        }
        return token;
    }

    private void assertNotExpired(Map<String, Object> claims) {
        Object exp = claims.get("exp");
        if (exp == null) {
            return;
        }
        Long epochSecond = longValue(exp);
        if (epochSecond == null || epochSecond <= Instant.now().getEpochSecond()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "api key is expired");
        }
    }

    private ObjectNode readRequestBody(byte[] requestBody) {
        try {
            JsonNode root = objectMapper.readTree(requestBody);
            if (!(root instanceof ObjectNode objectNode)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "request body must be a json object");
            }
            return objectNode;
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid request json");
        }
    }

    private String requireModelCode(ObjectNode body) {
        String model = body.path("model").asText("");
        if (model.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "model is required");
        }
        return model;
    }

    private GatewayMapper.GatewayModelRouteRow findAuthorizedRoute(AuthenticatedApiKey apiKey, String modelCode) {
        GatewayMapper.GatewayModelRouteRow route = mapper.findModelRoute(modelCode);
        if (route == null || !"ENABLED".equals(route.modelStatus()) || !"ENABLED".equals(route.providerStatus())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "model not found");
        }
        if (!apiKey.ownerUserId().equals(route.ownerUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "model access denied");
        }
        long scopeCount = mapper.countModelScopes(apiKey.id());
        if (scopeCount > 0 && mapper.countModelInScope(apiKey.id(), route.modelId()) == 0) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "model outside api key scope");
        }
        if (!"OPENAI_CHAT".equals(route.protocolType()) && !"CUSTOM_HTTP".equals(route.protocolType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "unsupported protocol");
        }
        return route;
    }

    private Map<String, String> providerHeaders(String providerSecret) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        if (providerSecret != null && !providerSecret.isBlank()) {
            headers.put("Authorization", "Bearer " + providerSecret);
        }
        return headers;
    }

    private String providerUrl(GatewayMapper.GatewayModelRouteRow route) {
        if ("CUSTOM_HTTP".equals(route.protocolType())) {
            return route.endpoint();
        }
        String endpoint = route.endpoint().endsWith("/")
            ? route.endpoint().substring(0, route.endpoint().length() - 1)
            : route.endpoint();
        return endpoint.endsWith("/chat/completions") ? endpoint : endpoint + "/chat/completions";
    }

    private void writeLog(
        AuthenticatedApiKey apiKey,
        GatewayMapper.GatewayModelRouteRow route,
        Instant requestStartedAt,
        Instant providerStartedAt,
        Instant providerEndedAt,
        Instant responseEndedAt,
        Long providerLatencyMs,
        Long totalLatencyMs,
        Integer httpStatus,
        String providerStatus,
        String status,
        String errorCode,
        String errorMessage
    ) {
        GatewayMapper.GatewayInvocationLogInsert log = new GatewayMapper.GatewayInvocationLogInsert();
        log.setRequestId(UUID.randomUUID().toString());
        log.setUserId(apiKey.ownerUserId());
        log.setApiKeyId(apiKey.id());
        log.setModelId(route.modelId());
        log.setProviderId(route.providerId());
        log.setRequestStartedAt(requestStartedAt);
        log.setProviderStartedAt(providerStartedAt);
        log.setProviderEndedAt(providerEndedAt);
        log.setResponseEndedAt(responseEndedAt);
        log.setProviderLatencyMs(providerLatencyMs);
        log.setTotalLatencyMs(totalLatencyMs);
        log.setHttpStatus(httpStatus);
        log.setProviderStatus(providerStatus);
        log.setStatus(status);
        log.setErrorCode(errorCode);
        log.setErrorMessage(errorMessage);
        log.setCreatedAt(responseEndedAt);
        mapper.insertInvocationLog(log);
    }

    private String stringClaim(Map<String, Object> claims, String key) {
        Object value = claims.get(key);
        return value instanceof String string ? string : null;
    }

    private Long longClaim(Map<String, Object> claims, String key) {
        return longValue(claims.get(key));
    }

    private Long longValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String string) {
            try {
                return Long.parseLong(string);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= 500 ? value : value.substring(0, 500);
    }

    private record AuthenticatedApiKey(Long id, Long ownerUserId) {
    }
}
