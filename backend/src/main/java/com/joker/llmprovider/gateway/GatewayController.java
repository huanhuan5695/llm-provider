package com.joker.llmprovider.gateway;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class GatewayController {
    private final GatewayService service;

    public GatewayController(GatewayService service) {
        this.service = service;
    }

    @PostMapping("/v1/chat/completions")
    public ResponseEntity<byte[]> chatCompletions(
        @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
        @RequestBody byte[] body
    ) {
        GatewayResponse response = service.chatCompletions(authorization, body);
        HttpHeaders headers = responseHeaders(response.headers());
        return new ResponseEntity<>(response.body(), headers, HttpStatusCode.valueOf(response.statusCode()));
    }

    private HttpHeaders responseHeaders(Map<String, List<String>> source) {
        HttpHeaders headers = new HttpHeaders();
        if (source == null) {
            return headers;
        }
        for (Map.Entry<String, List<String>> entry : source.entrySet()) {
            if ("transfer-encoding".equalsIgnoreCase(entry.getKey())
                || "content-length".equalsIgnoreCase(entry.getKey())
                || "connection".equalsIgnoreCase(entry.getKey())) {
                continue;
            }
            headers.put(entry.getKey(), entry.getValue());
        }
        return headers;
    }
}
