package com.joker.llmprovider.core.transform;

public record TransformRule(
    TransformTargetType targetType,
    String targetPath,
    TransformOperation operation,
    String valueJson,
    int priority
) {
    public static TransformRule body(String targetPath, TransformOperation operation, String valueJson, int priority) {
        return new TransformRule(TransformTargetType.BODY, targetPath, operation, valueJson, priority);
    }

    public static TransformRule header(String targetPath, TransformOperation operation, String valueJson, int priority) {
        return new TransformRule(TransformTargetType.HEADER, targetPath, operation, valueJson, priority);
    }
}

