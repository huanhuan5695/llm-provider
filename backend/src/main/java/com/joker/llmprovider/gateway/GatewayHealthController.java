package com.joker.llmprovider.gateway;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class GatewayHealthController {
    @GetMapping("/v1/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}

