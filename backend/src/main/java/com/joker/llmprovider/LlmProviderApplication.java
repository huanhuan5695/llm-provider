package com.joker.llmprovider;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan({"com.joker.llmprovider.admin.user", "com.joker.llmprovider.admin.console", "com.joker.llmprovider.gateway"})
public class LlmProviderApplication {
    public static void main(String[] args) {
        SpringApplication.run(LlmProviderApplication.class, args);
    }
}
