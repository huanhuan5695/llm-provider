package com.joker.llmprovider.core.http;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.BufferedSource;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class OkHttpModelHttpClient implements ModelHttpClient {
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient okHttpClient;

    public OkHttpModelHttpClient(OkHttpClient okHttpClient) {
        this.okHttpClient = okHttpClient;
    }

    @Override
    public ModelHttpResponse execute(ModelHttpRequest request) {
        Request okRequest = buildRequest(request);
        long start = System.nanoTime();

        try (Response response = okHttpClient.newCall(okRequest).execute()) {
            byte[] body = response.body() == null ? new byte[0] : response.body().bytes();
            return new ModelHttpResponse(
                response.code(),
                response.headers().toMultimap(),
                body,
                Duration.ofNanos(System.nanoTime() - start)
            );
        } catch (IOException e) {
            throw new ModelHttpException("MODEL_HTTP_CALL_FAILED", e);
        }
    }

    @Override
    public CompletableFuture<ModelHttpResponse> executeAsync(ModelHttpRequest request) {
        CompletableFuture<ModelHttpResponse> future = new CompletableFuture<>();
        Request okRequest = buildRequest(request);
        long start = System.nanoTime();

        okHttpClient.newCall(okRequest).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                future.completeExceptionally(new ModelHttpException("MODEL_HTTP_CALL_FAILED", e));
            }

            @Override
            public void onResponse(Call call, Response response) {
                try (response) {
                    byte[] body = response.body() == null ? new byte[0] : response.body().bytes();
                    future.complete(new ModelHttpResponse(
                        response.code(),
                        response.headers().toMultimap(),
                        body,
                        Duration.ofNanos(System.nanoTime() - start)
                    ));
                } catch (Exception e) {
                    future.completeExceptionally(e);
                }
            }
        });

        return future;
    }

    @Override
    public void stream(ModelHttpRequest request, ModelStreamListener listener) {
        Request okRequest = buildRequest(request);

        okHttpClient.newCall(okRequest).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                listener.onError(e);
            }

            @Override
            public void onResponse(Call call, Response response) {
                try (response) {
                    listener.onOpen(response.code(), response.headers().toMultimap());
                    if (response.body() == null) {
                        listener.onComplete();
                        return;
                    }
                    try (BufferedSource source = response.body().source()) {
                        while (!source.exhausted()) {
                            String line = source.readUtf8Line();
                            if (line != null) {
                                listener.onChunk(line);
                            }
                        }
                    }
                    listener.onComplete();
                } catch (Exception e) {
                    listener.onError(e);
                }
            }
        });
    }

    private Request buildRequest(ModelHttpRequest request) {
        Request.Builder builder = new Request.Builder().url(request.url());
        for (Map.Entry<String, String> header : request.headers().entrySet()) {
            builder.header(header.getKey(), header.getValue());
        }
        byte[] body = request.body() == null ? new byte[0] : request.body();
        RequestBody requestBody = RequestBody.create(body, JSON);
        return builder.method(request.method(), allowsBody(request.method()) ? requestBody : null).build();
    }

    private boolean allowsBody(String method) {
        return !"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method);
    }
}

