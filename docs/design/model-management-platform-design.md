# Model Management Platform Design

## Goal

Build a frontend/backend separated model management platform for managing users, provider credentials, model routes, API keys, request transformation, response post-processing, usage extraction, and invocation logs.

## Key Decisions

- Frontend: React, TypeScript, Vite.
- Backend: Java 21, Spring Boot 4.1.0, Maven.
- HTTP client for third-party model calls: OkHttp.
- Database: H2 in-memory SQL by default; PostgreSQL/MySQL can be configured for production.
- Schema migration: Flyway.
- Deployment shape: modular monolith first, with clear module/package boundaries.
- External model protocols are not forced into OpenAI-compatible shape. The platform supports multiple native protocol endpoints.

## Backend Modules

- `admin`: login, user management, provider management, model management, API key management, logs.
- `gateway`: external model invocation endpoints and streaming forwarding.
- `core`: shared model metadata, invocation context, transformation rules, usage extraction, HTTP client contracts.
- `adapters`: provider-specific request construction and response handling.
- `bootstrap`: root user initialization.

## Invocation Flow

```text
Client request
  -> Protocol endpoint
  -> API key authentication
  -> User status check
  -> Model permission check
  -> Request transform pipeline
  -> Provider adapter
  -> OkHttp model HTTP client
  -> Response transform pipeline
  -> Usage extraction
  -> Invocation recording
  -> Client response
```

## Protocol Support

Initial protocol types:

- `OPENAI_CHAT`
- `OPENAI_RESPONSES`
- `ANTHROPIC_MESSAGES`
- `DOUBAO_RESPONSES`
- `CUSTOM_HTTP`

The platform unifies authentication, permission checks, routing, transformations, usage extraction, and logs, but keeps each protocol's request and response body native.

## Database Overview

Core tables:

- `sys_user`
- `sys_role`
- `sys_user_role`
- `llm_provider`
- `llm_model`
- `api_key`
- `api_key_model_scope`
- `llm_model_parameter_rule`
- `llm_response_transform_rule`
- `llm_usage_extraction_rule`
- `llm_invocation_log`
- `llm_usage_daily`

## Rule Engines

Request parameter transformation uses JSON Pointer paths and supports:

- `SET`
- `OVERRIDE`
- `APPEND`
- `PREPEND`
- `REMOVE`
- `RENAME`
- `CLAMP`

Response transformation supports both body and headers:

- body paths use JSON Pointer
- header paths use header names
- values can reference invocation context variables such as `${request_id}`, `${model_code}`, `${total_latency_ms}`

Usage extraction supports:

- non-streaming body extraction
- streaming SSE event extraction
- header extraction
- Java `UsageExtractor` extension points for complex providers

## Security

- A root user is initialized during service bootstrap if no root exists.
- Root can manage all users.
- Users can create their own model API keys.
- API key plaintext is returned only once; the database stores only prefix and hash.

