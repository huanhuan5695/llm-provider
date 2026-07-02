package com.joker.llmprovider.core.http;

import java.util.concurrent.CompletableFuture;

public interface ModelHttpClient {
    ModelHttpResponse execute(ModelHttpRequest request);

    CompletableFuture<ModelHttpResponse> executeAsync(ModelHttpRequest request);

    void stream(ModelHttpRequest request, ModelStreamListener listener);
}

