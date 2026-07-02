package com.joker.llmprovider.config;

import com.joker.llmprovider.core.http.ModelHttpClient;
import com.joker.llmprovider.core.http.OkHttpModelHttpClient;
import okhttp3.ConnectionPool;
import okhttp3.OkHttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Configuration
public class OkHttpConfig {
    @Bean
    public OkHttpClient modelOkHttpClient() {
        return new OkHttpClient.Builder()
            .connectTimeout(Duration.ofSeconds(10))
            .readTimeout(Duration.ofSeconds(120))
            .writeTimeout(Duration.ofSeconds(30))
            .connectionPool(new ConnectionPool(100, 5, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .build();
    }

    @Bean
    public ModelHttpClient modelHttpClient(OkHttpClient modelOkHttpClient) {
        return new OkHttpModelHttpClient(modelOkHttpClient);
    }
}

