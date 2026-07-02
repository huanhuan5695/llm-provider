# Gateway API Key Auth Design

## Scope

Implement the first usable model invocation gateway. The first slice supports non-streaming `POST /v1/chat/completions` for `OPENAI_CHAT` and `CUSTOM_HTTP` models.

## Request Flow

Clients call the gateway with `Authorization: Bearer <jwt>` and a JSON body containing the platform `model` code. The gateway verifies the JWT signature, expiration, API key database record, key status, owner user, and model scope. If the model is allowed, it resolves the model and provider, rewrites the outgoing JSON `model` value to `provider_model_code`, and calls the provider through `ModelHttpClient`.

## Error Handling

Missing or malformed credentials return `401`. Disabled, expired, or out-of-scope API keys return `403`. Unknown or disabled models return `404`. Unsupported protocols return `400`. Provider HTTP responses are passed through with their status and body.

## Logging

Each accepted gateway attempt writes `llm_invocation_log` with request id, user, API key, model, provider, HTTP status, status, latency, and error details. Usage extraction and daily aggregation remain out of scope for this slice.
