package com.joker.llmprovider.core.transform;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Comparator;
import java.util.List;

public class JsonBodyTransformService {
    private final ObjectMapper objectMapper;

    public JsonBodyTransformService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void apply(ObjectNode body, List<TransformRule> rules) {
        rules.stream()
            .filter(rule -> rule.targetType() == TransformTargetType.BODY)
            .sorted(Comparator.comparingInt(TransformRule::priority))
            .forEach(rule -> applyRule(body, rule));
    }

    private void applyRule(ObjectNode body, TransformRule rule) {
        switch (rule.operation()) {
            case SET -> setIfMissing(body, rule.targetPath(), parse(rule.valueJson()));
            case OVERRIDE -> setValue(body, rule.targetPath(), parse(rule.valueJson()));
            case APPEND -> appendValue(body, rule.targetPath(), parse(rule.valueJson()));
            case PREPEND -> prependValue(body, rule.targetPath(), parse(rule.valueJson()));
            case REMOVE -> removeValue(body, rule.targetPath());
            case RENAME -> renameValue(body, rule.targetPath(), parse(rule.valueJson()).asText());
            case CLAMP -> clampValue(body, rule.targetPath(), parse(rule.valueJson()));
            case MASK -> setValue(body, rule.targetPath(), objectMapper.getNodeFactory().textNode("***"));
        }
    }

    private JsonNode parse(String valueJson) {
        if (valueJson == null) {
            return null;
        }
        try {
            return objectMapper.readTree(valueJson);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid transform rule JSON value: " + valueJson, e);
        }
    }

    private void setIfMissing(ObjectNode root, String pointer, JsonNode value) {
        if (root.at(pointer).isMissingNode()) {
            setValue(root, pointer, value);
        }
    }

    private void setValue(ObjectNode root, String pointer, JsonNode value) {
        PathParts parts = PathParts.from(pointer);
        ObjectNode parent = ensureParent(root, parts.parentPointer());
        parent.set(parts.leaf(), value);
    }

    private void appendValue(ObjectNode root, String pointer, JsonNode value) {
        ArrayNode array = ensureArray(root, pointer);
        array.add(value);
    }

    private void prependValue(ObjectNode root, String pointer, JsonNode value) {
        ArrayNode array = ensureArray(root, pointer);
        array.insert(0, value);
    }

    private void removeValue(ObjectNode root, String pointer) {
        PathParts parts = PathParts.from(pointer);
        JsonNode parent = root.at(parts.parentPointer());
        if (parent instanceof ObjectNode objectParent) {
            objectParent.remove(parts.leaf());
        }
    }

    private void renameValue(ObjectNode root, String fromPointer, String toPointer) {
        JsonNode value = root.at(fromPointer);
        if (value.isMissingNode()) {
            return;
        }
        setValue(root, toPointer, value);
        removeValue(root, fromPointer);
    }

    private void clampValue(ObjectNode root, String pointer, JsonNode config) {
        JsonNode current = root.at(pointer);
        if (!current.isNumber()) {
            return;
        }
        double min = config.path("min").asDouble(Double.NEGATIVE_INFINITY);
        double max = config.path("max").asDouble(Double.POSITIVE_INFINITY);
        double clamped = Math.max(min, Math.min(max, current.asDouble()));
        setValue(root, pointer, objectMapper.getNodeFactory().numberNode(clamped));
    }

    private ArrayNode ensureArray(ObjectNode root, String pointer) {
        JsonNode existing = root.at(pointer);
        if (existing instanceof ArrayNode arrayNode) {
            return arrayNode;
        }
        ArrayNode array = objectMapper.createArrayNode();
        setValue(root, pointer, array);
        return array;
    }

    private ObjectNode ensureParent(ObjectNode root, String parentPointer) {
        if (parentPointer.isEmpty()) {
            return root;
        }
        JsonNode existing = root.at(parentPointer);
        if (existing instanceof ObjectNode objectNode) {
            return objectNode;
        }
        throw new IllegalArgumentException("Parent path does not exist or is not an object: " + parentPointer);
    }

    private record PathParts(String parentPointer, String leaf) {
        static PathParts from(String pointer) {
            if (pointer == null || pointer.isBlank() || !pointer.startsWith("/")) {
                throw new IllegalArgumentException("JSON pointer must start with /: " + pointer);
            }
            int lastSlash = pointer.lastIndexOf('/');
            String parent = lastSlash == 0 ? "" : pointer.substring(0, lastSlash);
            String leaf = pointer.substring(lastSlash + 1);
            return new PathParts(parent, leaf);
        }
    }
}

