package com.joker.llmprovider.core.http;

public class ModelHttpException extends RuntimeException {
    private final String code;

    public ModelHttpException(String code, Throwable cause) {
        super(code, cause);
        this.code = code;
    }

    public String code() {
        return code;
    }
}

