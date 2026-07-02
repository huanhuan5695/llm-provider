package com.joker.llmprovider.bootstrap;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "llm-provider.security")
public record RootBootstrapProperties(
    String rootUsername,
    String rootPassword,
    String apiKeyJwtSecret,
    String apiKeyEncryptionSecret
) {
}
