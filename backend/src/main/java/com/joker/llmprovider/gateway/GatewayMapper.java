package com.joker.llmprovider.gateway;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;

@Mapper
public interface GatewayMapper {
    @Select("""
        select
            id as id,
            owner_user_id as ownerUserId,
            jwt_id as jwtId,
            token_ciphertext as tokenCiphertext,
            status as status,
            expires_at as expiresAt
        from api_key
        where jwt_id = #{jwtId}
        """)
    GatewayApiKeyRow findApiKeyByJwtId(@Param("jwtId") String jwtId);

    @Select("select count(1) from api_key_model_scope where api_key_id = #{apiKeyId}")
    long countModelScopes(@Param("apiKeyId") Long apiKeyId);

    @Select("""
        select count(1)
        from api_key_model_scope
        where api_key_id = #{apiKeyId}
            and model_id = #{modelId}
        """)
    long countModelInScope(@Param("apiKeyId") Long apiKeyId, @Param("modelId") Long modelId);

    @Select("""
        select
            m.id as modelId,
            m.provider_id as providerId,
            m.owner_user_id as ownerUserId,
            m.model_code as modelCode,
            m.provider_model_code as providerModelCode,
            m.protocol_type as protocolType,
            m.status as modelStatus,
            p.endpoint as endpoint,
            p.encrypted_secret as providerSecret,
            p.status as providerStatus
        from llm_model m
        join llm_provider p on p.id = m.provider_id
        where m.model_code = #{modelCode}
        limit 1
        """)
    GatewayModelRouteRow findModelRoute(@Param("modelCode") String modelCode);

    @Update("update api_key set last_used_at = #{now} where id = #{apiKeyId}")
    void updateApiKeyLastUsedAt(@Param("apiKeyId") Long apiKeyId, @Param("now") Instant now);

    @Insert("""
        insert into llm_invocation_log (
            request_id, user_id, api_key_id, model_id, provider_id, stream,
            request_started_at, provider_started_at, provider_ended_at, response_ended_at,
            provider_latency_ms, total_latency_ms, http_status, provider_status, status,
            error_code, error_message, created_at
        ) values (
            #{requestId}, #{userId}, #{apiKeyId}, #{modelId}, #{providerId}, false,
            #{requestStartedAt}, #{providerStartedAt}, #{providerEndedAt}, #{responseEndedAt},
            #{providerLatencyMs}, #{totalLatencyMs}, #{httpStatus}, #{providerStatus}, #{status},
            #{errorCode}, #{errorMessage}, #{createdAt}
        )
        """)
    void insertInvocationLog(GatewayInvocationLogInsert log);

    record GatewayApiKeyRow(
        Long id,
        Long ownerUserId,
        String jwtId,
        String tokenCiphertext,
        String status,
        Instant expiresAt
    ) {
    }

    record GatewayModelRouteRow(
        Long modelId,
        Long providerId,
        Long ownerUserId,
        String modelCode,
        String providerModelCode,
        String protocolType,
        String modelStatus,
        String endpoint,
        String providerSecret,
        String providerStatus
    ) {
    }

    class GatewayInvocationLogInsert {
        private String requestId;
        private Long userId;
        private Long apiKeyId;
        private Long modelId;
        private Long providerId;
        private Instant requestStartedAt;
        private Instant providerStartedAt;
        private Instant providerEndedAt;
        private Instant responseEndedAt;
        private Long providerLatencyMs;
        private Long totalLatencyMs;
        private Integer httpStatus;
        private String providerStatus;
        private String status;
        private String errorCode;
        private String errorMessage;
        private Instant createdAt;

        public String getRequestId() {
            return requestId;
        }

        public void setRequestId(String requestId) {
            this.requestId = requestId;
        }

        public Long getUserId() {
            return userId;
        }

        public void setUserId(Long userId) {
            this.userId = userId;
        }

        public Long getApiKeyId() {
            return apiKeyId;
        }

        public void setApiKeyId(Long apiKeyId) {
            this.apiKeyId = apiKeyId;
        }

        public Long getModelId() {
            return modelId;
        }

        public void setModelId(Long modelId) {
            this.modelId = modelId;
        }

        public Long getProviderId() {
            return providerId;
        }

        public void setProviderId(Long providerId) {
            this.providerId = providerId;
        }

        public Instant getRequestStartedAt() {
            return requestStartedAt;
        }

        public void setRequestStartedAt(Instant requestStartedAt) {
            this.requestStartedAt = requestStartedAt;
        }

        public Instant getProviderStartedAt() {
            return providerStartedAt;
        }

        public void setProviderStartedAt(Instant providerStartedAt) {
            this.providerStartedAt = providerStartedAt;
        }

        public Instant getProviderEndedAt() {
            return providerEndedAt;
        }

        public void setProviderEndedAt(Instant providerEndedAt) {
            this.providerEndedAt = providerEndedAt;
        }

        public Instant getResponseEndedAt() {
            return responseEndedAt;
        }

        public void setResponseEndedAt(Instant responseEndedAt) {
            this.responseEndedAt = responseEndedAt;
        }

        public Long getProviderLatencyMs() {
            return providerLatencyMs;
        }

        public void setProviderLatencyMs(Long providerLatencyMs) {
            this.providerLatencyMs = providerLatencyMs;
        }

        public Long getTotalLatencyMs() {
            return totalLatencyMs;
        }

        public void setTotalLatencyMs(Long totalLatencyMs) {
            this.totalLatencyMs = totalLatencyMs;
        }

        public Integer getHttpStatus() {
            return httpStatus;
        }

        public void setHttpStatus(Integer httpStatus) {
            this.httpStatus = httpStatus;
        }

        public String getProviderStatus() {
            return providerStatus;
        }

        public void setProviderStatus(String providerStatus) {
            this.providerStatus = providerStatus;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public String getErrorCode() {
            return errorCode;
        }

        public void setErrorCode(String errorCode) {
            this.errorCode = errorCode;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public void setErrorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(Instant createdAt) {
            this.createdAt = createdAt;
        }
    }
}
