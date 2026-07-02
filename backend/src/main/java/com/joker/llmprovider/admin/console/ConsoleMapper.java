package com.joker.llmprovider.admin.console;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.Instant;
import java.util.List;

@Mapper
public interface ConsoleMapper {
    @Select("select count(1) from llm_invocation_log where cast(created_at as date) = current_date")
    long countRequestsToday();

    @Select("select count(1) from llm_invocation_log where cast(created_at as date) = current_date and status = 'SUCCESS'")
    long countSuccessToday();

    @Select("select coalesce(sum(total_tokens), 0) from llm_invocation_log where cast(created_at as date) = current_date")
    long sumTokensToday();

    @Select("select coalesce(avg(total_latency_ms), 0) from llm_invocation_log where cast(created_at as date) = current_date")
    long avgLatencyToday();

    @Select("""
        select
            m.id as id,
            m.model_code as modelCode,
            m.display_name as displayName,
            p.name as providerName,
            u.username as ownerUsername,
            m.protocol_type as protocolType,
            m.provider_model_code as providerModelCode,
            m.status as status,
            m.support_stream as supportStream,
            m.created_at as createdAt
        from llm_model m
        join llm_provider p on p.id = m.provider_id
        join sys_user u on u.id = m.owner_user_id
        order by m.created_at desc, m.id desc
        """)
    List<ModelRow> listModels();

    @Select("""
        select
            m.id as id,
            m.model_code as modelCode,
            m.display_name as displayName,
            p.name as providerName,
            u.username as ownerUsername,
            m.protocol_type as protocolType,
            m.provider_model_code as providerModelCode,
            m.status as status,
            m.support_stream as supportStream,
            m.created_at as createdAt
        from llm_model m
        join llm_provider p on p.id = m.provider_id
        join sys_user u on u.id = m.owner_user_id
        where m.owner_user_id = #{ownerUserId}
        order by m.created_at desc, m.id desc
        """)
    List<ModelRow> listModelsByOwner(@Param("ownerUserId") Long ownerUserId);

    @Select("""
        select
            p.id as id,
            p.name as name,
            p.provider_type as providerType,
            p.endpoint as endpoint,
            p.status as status,
            p.created_at as createdAt,
            u.username as ownerUsername
        from llm_provider p
        join sys_user u on u.id = p.owner_user_id
        order by p.created_at desc, p.id desc
        """)
    List<ProviderRow> listProviders();

    @Select("""
        select
            p.id as id,
            p.name as name,
            p.provider_type as providerType,
            p.endpoint as endpoint,
            p.status as status,
            p.created_at as createdAt,
            u.username as ownerUsername
        from llm_provider p
        join sys_user u on u.id = p.owner_user_id
        where p.owner_user_id = #{ownerUserId}
        order by p.created_at desc, p.id desc
        """)
    List<ProviderRow> listProvidersByOwner(@Param("ownerUserId") Long ownerUserId);

    @Select("""
        select
            m.id as id,
            m.provider_id as providerId,
            m.model_code as modelCode,
            m.provider_model_code as providerModelCode,
            m.protocol_type as protocolType,
            m.status as status
        from llm_model m
        where m.provider_id = #{providerId}
        order by m.created_at desc, m.id desc
        """)
    List<ModelOptionRow> listProviderModels(@Param("providerId") Long providerId);

    @Select("""
        select
            m.id as id,
            m.provider_id as providerId,
            m.model_code as modelCode,
            m.provider_model_code as providerModelCode,
            m.protocol_type as protocolType,
            m.status as status
        from llm_model m
        where m.provider_id = #{providerId}
            and m.owner_user_id = #{ownerUserId}
        order by m.created_at desc, m.id desc
        """)
    List<ModelOptionRow> listProviderModelsByOwner(@Param("providerId") Long providerId, @Param("ownerUserId") Long ownerUserId);

    @Select("""
        select
            u.id as id,
            u.username as username,
            u.display_name as displayName,
            u.email as email,
            u.status as status,
            u.is_root as root,
            u.created_at as createdAt
        from sys_user u
        order by u.is_root desc, u.created_at asc
        """)
    List<UserRow> listUsers();

    @Select("""
        select
            u.id as id,
            u.username as username,
            u.display_name as displayName,
            u.email as email,
            u.status as status,
            u.is_root as root,
            u.created_at as createdAt
        from sys_user u
        where u.id = #{userId}
        """)
    List<UserRow> listUserById(@Param("userId") Long userId);

    @Select("""
        select
            r.id as id,
            r.code as code,
            r.name as name,
            count(ur.user_id) as userCount
        from sys_role r
        left join sys_user_role ur on ur.role_id = r.id
        group by r.id, r.code, r.name
        order by
            case r.code
                when 'ROOT' then 1
                when 'ADMIN' then 2
                when 'USER' then 3
                else 99
            end,
            r.code asc
        """)
    List<RbacRoleRow> listRbacRoles();

    @Select("""
        select
            k.id as id,
            k.name as name,
            k.key_prefix as keyPrefix,
            k.status as status,
            k.created_at as createdAt,
            k.expires_at as expiresAt,
            u.username as ownerUsername
        from api_key k
        join sys_user u on u.id = k.owner_user_id
        order by k.created_at desc, k.id desc
        """)
    List<ApiKeyRow> listApiKeys();

    @Select("""
        select
            k.id as id,
            k.name as name,
            k.key_prefix as keyPrefix,
            k.status as status,
            k.created_at as createdAt,
            k.expires_at as expiresAt,
            u.username as ownerUsername
        from api_key k
        join sys_user u on u.id = k.owner_user_id
        where k.owner_user_id = #{ownerUserId}
        order by k.created_at desc, k.id desc
        """)
    List<ApiKeyRow> listApiKeysByOwner(@Param("ownerUserId") Long ownerUserId);

    @Select("""
        select
            l.id as id,
            l.request_id as requestId,
            l.created_at as createdAt,
            coalesce(m.model_code, '-') as modelCode,
            coalesce(u.username, '-') as username,
            coalesce(l.total_tokens, 0) as totalTokens,
            coalesce(l.total_latency_ms, l.provider_latency_ms, 0) as latencyMs,
            l.status as status
        from llm_invocation_log l
        left join llm_model m on m.id = l.model_id
        left join sys_user u on u.id = l.user_id
        order by l.created_at desc, l.id desc
        limit 20
        """)
    List<InvocationLogRow> listLogs();

    @Select("""
        select
            r.id as id,
            m.model_code as modelCode,
            coalesce(r.protocol_type, m.protocol_type) as protocolType,
            r.name as name,
            r.target_path as targetPath,
            r.operation as operation,
            r.value_json as valueJson,
            r.priority as priority,
            r.enabled as enabled,
            r.created_at as createdAt
        from llm_model_parameter_rule r
        join llm_model m on m.id = r.model_id
        order by r.priority asc, r.created_at desc, r.id desc
        """)
    List<RequestRuleRow> listRequestRules();

    @Select("select count(1) from llm_model_parameter_rule where enabled = true")
    long countRequestRules();

    @Select("select count(1) from llm_response_transform_rule where enabled = true")
    long countResponseRules();

    @Select("select count(1) from llm_usage_extraction_rule where enabled = true")
    long countUsageRules();

    @Select("select id from sys_user where is_root = true order by id limit 1")
    Long findRootUserId();

    @Select("""
        select
            id as id,
            username as username,
            display_name as displayName,
            email as email,
            is_root as root
        from sys_user
        where username = #{username}
            and status = 'ENABLED'
        order by id
        limit 1
        """)
    UserIdentityRow findEnabledUserIdentityByUsername(@Param("username") String username);

    @Select("""
        select
            id as id,
            username as username,
            display_name as displayName,
            email as email,
            is_root as root
        from sys_user
        where is_root = false
            and status = 'ENABLED'
        order by
            case username when 'user' then 0 else 1 end,
            id
        limit 1
        """)
    UserIdentityRow findFirstEnabledOrdinaryUser();

    @Select("""
        select r.code
        from sys_user_role ur
        join sys_role r on r.id = ur.role_id
        where ur.user_id = #{userId}
        order by
            case r.code
                when 'ROOT' then 1
                when 'ADMIN' then 2
                when 'USER' then 3
                else 99
            end,
            r.code asc
        """)
    List<String> listUserRoleCodes(@Param("userId") Long userId);

    @Select("select id from sys_role where code = #{code} limit 1")
    Long findRoleIdByCode(@Param("code") String code);

    @Select("select id from llm_provider where name = #{name} order by id limit 1")
    Long findProviderIdByName(@Param("name") String name);

    @Select("select id from llm_provider where name = #{name} and owner_user_id = #{ownerUserId} order by id limit 1")
    Long findProviderIdByNameForOwner(@Param("name") String name, @Param("ownerUserId") Long ownerUserId);

    @Select("select id from llm_model where model_code = #{modelCode} order by id limit 1")
    Long findModelIdByCode(@Param("modelCode") String modelCode);

    @Select("select id from llm_model where model_code = #{modelCode} and owner_user_id = #{ownerUserId} order by id limit 1")
    Long findModelIdByCodeForOwner(@Param("modelCode") String modelCode, @Param("ownerUserId") Long ownerUserId);

    @Select("""
        select model_code
        from llm_model
        where id in (
            select model_id from api_key_model_scope where api_key_id = #{apiKeyId}
        )
        order by model_code asc
        """)
    List<String> listApiKeyModelCodes(@Param("apiKeyId") Long apiKeyId);

    @Select("""
        select
            id as id,
            owner_user_id as ownerUserId,
            name as name,
            key_prefix as keyPrefix,
            jwt_id as jwtId,
            token_ciphertext as tokenCiphertext,
            status as status,
            expires_at as expiresAt
        from api_key
        where id = #{apiKeyId}
        """)
    ApiKeySecretRow findApiKeySecret(@Param("apiKeyId") Long apiKeyId);

    @Select("select count(1) from llm_provider where id = #{providerId} and owner_user_id = #{ownerUserId}")
    long countProviderByOwner(@Param("providerId") Long providerId, @Param("ownerUserId") Long ownerUserId);

    @Select("""
        select
            id as id,
            name as name,
            provider_type as providerType,
            endpoint as endpoint,
            encrypted_secret as encryptedSecret,
            status as status
        from llm_provider
        where id = #{providerId}
        """)
    ProviderSecretRow findProviderSecret(@Param("providerId") Long providerId);

    @Select("""
        select
            id as id,
            provider_id as providerId,
            model_code as modelCode,
            provider_model_code as providerModelCode,
            protocol_type as protocolType,
            status as status
        from llm_model
        where id = #{modelId}
        """)
    ModelProbeRow findModelProbe(@Param("modelId") Long modelId);

    @Insert("""
        insert into llm_provider (
            owner_user_id, name, provider_type, endpoint, encrypted_secret, status, created_at, updated_at
        ) values (
            #{ownerUserId}, #{name}, #{providerType}, #{endpoint}, #{encryptedSecret}, #{status}, #{now}, #{now}
        )
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insertProvider(ProviderInsert provider);

    @Insert("""
        insert into llm_model (
            provider_id, owner_user_id, model_code, provider_model_code, display_name,
            protocol_type, input_schema_type, output_schema_type, parameter_policy,
            preserve_unknown_params, support_stream, status, created_at, updated_at
        ) values (
            #{providerId}, #{ownerUserId}, #{modelCode}, #{providerModelCode}, #{displayName},
            #{protocolType}, #{protocolType}, #{protocolType}, 'TRANSPARENT',
            true, #{supportStream}, #{status}, #{now}, #{now}
        )
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insertModel(ModelInsert model);

    @Insert("""
        insert into llm_model_parameter_rule (
            model_id, protocol_type, name, target_path, operation, value_json,
            priority, enabled, created_at, updated_at
        ) values (
            #{modelId}, #{protocolType}, #{name}, #{targetPath}, #{operation}, #{valueJson},
            #{priority}, #{enabled}, #{now}, #{now}
        )
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insertRequestRule(RequestRuleInsert rule);

    @Insert("""
        insert into sys_user (
            username, password_hash, display_name, email, status, is_root, created_at, updated_at
        ) values (
            #{username}, #{passwordHash}, #{displayName}, #{email}, #{status}, false, #{now}, #{now}
        )
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insertUser(UserInsert user);

    @Insert("insert into sys_user_role (user_id, role_id) values (#{userId}, #{roleId})")
    void insertUserRole(@Param("userId") Long userId, @Param("roleId") Long roleId);

    @Insert("""
        insert into api_key (
            owner_user_id, name, key_prefix, jwt_id, token_ciphertext, status, expires_at, created_at
        ) values (
            #{ownerUserId}, #{name}, #{keyPrefix}, #{jwtId}, #{tokenCiphertext}, #{status}, #{expiresAt}, #{now}
        )
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insertApiKey(ApiKeyInsert apiKey);

    @Insert("insert into api_key_model_scope (api_key_id, model_id) values (#{apiKeyId}, #{modelId})")
    void insertApiKeyModelScope(@Param("apiKeyId") Long apiKeyId, @Param("modelId") Long modelId);

    @org.apache.ibatis.annotations.Update("update api_key set status = #{status} where id = #{apiKeyId}")
    void updateApiKeyStatus(@Param("apiKeyId") Long apiKeyId, @Param("status") String status);

    class ProviderInsert {
        private Long id;
        private Long ownerUserId;
        private String name;
        private String providerType;
        private String endpoint;
        private String encryptedSecret;
        private String status;
        private Instant now;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public Long getOwnerUserId() {
            return ownerUserId;
        }

        public void setOwnerUserId(Long ownerUserId) {
            this.ownerUserId = ownerUserId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getProviderType() {
            return providerType;
        }

        public void setProviderType(String providerType) {
            this.providerType = providerType;
        }

        public String getEndpoint() {
            return endpoint;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public String getEncryptedSecret() {
            return encryptedSecret;
        }

        public void setEncryptedSecret(String encryptedSecret) {
            this.encryptedSecret = encryptedSecret;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public Instant getNow() {
            return now;
        }

        public void setNow(Instant now) {
            this.now = now;
        }
    }

    class ModelInsert {
        private Long id;
        private Long providerId;
        private Long ownerUserId;
        private String modelCode;
        private String providerModelCode;
        private String displayName;
        private String protocolType;
        private boolean supportStream;
        private String status;
        private Instant now;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public Long getProviderId() {
            return providerId;
        }

        public void setProviderId(Long providerId) {
            this.providerId = providerId;
        }

        public Long getOwnerUserId() {
            return ownerUserId;
        }

        public void setOwnerUserId(Long ownerUserId) {
            this.ownerUserId = ownerUserId;
        }

        public String getModelCode() {
            return modelCode;
        }

        public void setModelCode(String modelCode) {
            this.modelCode = modelCode;
        }

        public String getProviderModelCode() {
            return providerModelCode;
        }

        public void setProviderModelCode(String providerModelCode) {
            this.providerModelCode = providerModelCode;
        }

        public String getDisplayName() {
            return displayName;
        }

        public void setDisplayName(String displayName) {
            this.displayName = displayName;
        }

        public String getProtocolType() {
            return protocolType;
        }

        public void setProtocolType(String protocolType) {
            this.protocolType = protocolType;
        }

        public boolean isSupportStream() {
            return supportStream;
        }

        public void setSupportStream(boolean supportStream) {
            this.supportStream = supportStream;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public Instant getNow() {
            return now;
        }

        public void setNow(Instant now) {
            this.now = now;
        }
    }

    class RequestRuleInsert {
        private Long id;
        private Long modelId;
        private String protocolType;
        private String name;
        private String targetPath;
        private String operation;
        private String valueJson;
        private int priority;
        private boolean enabled;
        private Instant now;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public Long getModelId() {
            return modelId;
        }

        public void setModelId(Long modelId) {
            this.modelId = modelId;
        }

        public String getProtocolType() {
            return protocolType;
        }

        public void setProtocolType(String protocolType) {
            this.protocolType = protocolType;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getTargetPath() {
            return targetPath;
        }

        public void setTargetPath(String targetPath) {
            this.targetPath = targetPath;
        }

        public String getOperation() {
            return operation;
        }

        public void setOperation(String operation) {
            this.operation = operation;
        }

        public String getValueJson() {
            return valueJson;
        }

        public void setValueJson(String valueJson) {
            this.valueJson = valueJson;
        }

        public int getPriority() {
            return priority;
        }

        public void setPriority(int priority) {
            this.priority = priority;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public Instant getNow() {
            return now;
        }

        public void setNow(Instant now) {
            this.now = now;
        }
    }

    class UserInsert {
        private Long id;
        private String username;
        private String passwordHash;
        private String displayName;
        private String email;
        private String status;
        private Instant now;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPasswordHash() {
            return passwordHash;
        }

        public void setPasswordHash(String passwordHash) {
            this.passwordHash = passwordHash;
        }

        public String getDisplayName() {
            return displayName;
        }

        public void setDisplayName(String displayName) {
            this.displayName = displayName;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public Instant getNow() {
            return now;
        }

        public void setNow(Instant now) {
            this.now = now;
        }
    }

    class ApiKeyInsert {
        private Long id;
        private Long ownerUserId;
        private String name;
        private String keyPrefix;
        private String jwtId;
        private String tokenCiphertext;
        private String status;
        private Instant expiresAt;
        private Instant now;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public Long getOwnerUserId() {
            return ownerUserId;
        }

        public void setOwnerUserId(Long ownerUserId) {
            this.ownerUserId = ownerUserId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getKeyPrefix() {
            return keyPrefix;
        }

        public void setKeyPrefix(String keyPrefix) {
            this.keyPrefix = keyPrefix;
        }

        public String getJwtId() {
            return jwtId;
        }

        public void setJwtId(String jwtId) {
            this.jwtId = jwtId;
        }

        public String getTokenCiphertext() {
            return tokenCiphertext;
        }

        public void setTokenCiphertext(String tokenCiphertext) {
            this.tokenCiphertext = tokenCiphertext;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public Instant getExpiresAt() {
            return expiresAt;
        }

        public void setExpiresAt(Instant expiresAt) {
            this.expiresAt = expiresAt;
        }

        public Instant getNow() {
            return now;
        }

        public void setNow(Instant now) {
            this.now = now;
        }
    }

    record ModelRow(
        Long id,
        String modelCode,
        String displayName,
        String providerName,
        String ownerUsername,
        String protocolType,
        String providerModelCode,
        String status,
        boolean supportStream,
        Instant createdAt
    ) {
    }

    record ProviderRow(Long id, String name, String providerType, String endpoint, String status, Instant createdAt, String ownerUsername) {
    }

    record ModelOptionRow(
        Long id,
        Long providerId,
        String modelCode,
        String providerModelCode,
        String protocolType,
        String status
    ) {
    }

    record ProviderSecretRow(
        Long id,
        String name,
        String providerType,
        String endpoint,
        String encryptedSecret,
        String status
    ) {
    }

    record ModelProbeRow(
        Long id,
        Long providerId,
        String modelCode,
        String providerModelCode,
        String protocolType,
        String status
    ) {
    }

    record UserRow(Long id, String username, String displayName, String email, String status, boolean root, Instant createdAt) {
    }

    record UserIdentityRow(Long id, String username, String displayName, String email, boolean root) {
    }

    record RbacRoleRow(Long id, String code, String name, long userCount) {
    }

    record ApiKeyRow(Long id, String name, String keyPrefix, String status, Instant createdAt, Instant expiresAt, String ownerUsername) {
    }

    record ApiKeySecretRow(
        Long id,
        Long ownerUserId,
        String name,
        String keyPrefix,
        String jwtId,
        String tokenCiphertext,
        String status,
        Instant expiresAt
    ) {
    }

    record RequestRuleRow(
        Long id,
        String modelCode,
        String protocolType,
        String name,
        String targetPath,
        String operation,
        String valueJson,
        int priority,
        boolean enabled,
        Instant createdAt
    ) {
    }

    record InvocationLogRow(
        Long id,
        String requestId,
        Instant createdAt,
        String modelCode,
        String username,
        long totalTokens,
        long latencyMs,
        String status
    ) {
    }
}
