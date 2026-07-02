package com.joker.llmprovider.core.transform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joker.llmprovider.core.invocation.InvocationContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class HeaderTransformService {
    private final ObjectMapper objectMapper = new ObjectMapper();

    public void apply(Map<String, List<String>> headers, List<TransformRule> rules, InvocationContext context) {
        rules.stream()
            .filter(rule -> rule.targetType() == TransformTargetType.HEADER)
            .sorted(Comparator.comparingInt(TransformRule::priority))
            .forEach(rule -> applyRule(headers, rule, context));
    }

    private void applyRule(Map<String, List<String>> headers, TransformRule rule, InvocationContext context) {
        String value = parseHeaderValue(rule.valueJson());
        if (value != null) {
            value = replaceVariables(value, context.variables());
        }

        switch (rule.operation()) {
            case SET -> headers.putIfAbsent(rule.targetPath(), List.of(value));
            case OVERRIDE -> headers.put(rule.targetPath(), List.of(value));
            case APPEND -> {
                List<String> values = new ArrayList<>(headers.getOrDefault(rule.targetPath(), List.of()));
                values.add(value);
                headers.put(rule.targetPath(), List.copyOf(values));
            }
            case REMOVE -> headers.remove(rule.targetPath());
            case RENAME -> {
                List<String> existing = headers.remove(rule.targetPath());
                if (existing != null) {
                    headers.put(value, existing);
                }
            }
            case MASK -> {
                if (headers.containsKey(rule.targetPath())) {
                    headers.put(rule.targetPath(), List.of("***"));
                }
            }
            default -> throw new IllegalArgumentException("Unsupported header operation: " + rule.operation());
        }
    }

    private String parseHeaderValue(String valueJson) {
        if (valueJson == null) {
            return null;
        }
        try {
            return objectMapper.readTree(valueJson).asText();
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid header transform value: " + valueJson, e);
        }
    }

    private String replaceVariables(String value, Map<String, String> variables) {
        String result = value;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            result = result.replace("${" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }
}

