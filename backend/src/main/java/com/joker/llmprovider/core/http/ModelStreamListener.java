package com.joker.llmprovider.core.http;

import java.util.List;
import java.util.Map;

public interface ModelStreamListener {
    void onOpen(int statusCode, Map<String, List<String>> headers);

    void onChunk(String chunk);

    void onComplete();

    void onError(Throwable error);
}

