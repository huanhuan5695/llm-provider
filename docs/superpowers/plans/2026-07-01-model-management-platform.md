# Model Management Platform Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the first backend and frontend foundation for a multi-protocol model management platform.

**Architecture:** Use a Spring Boot Maven modular monolith for backend APIs and model gateway behavior. Keep protocol parsing, request transformation, provider HTTP calls, response transformation, usage extraction, and invocation recording as separate components. Use React/Vite for the management console.

**Tech Stack:** Java 21, Spring Boot 4.1.0, Maven, OkHttp, Jackson, Flyway, H2, PostgreSQL driver, React, TypeScript, Vite.

---

## File Structure

- `backend/pom.xml`: Maven build and dependencies.
- `backend/src/main/java/com/joker/llmprovider/LlmProviderApplication.java`: Spring Boot entrypoint.
- `backend/src/main/resources/application.yml`: default H2 and root bootstrap config.
- `backend/src/main/resources/db/migration/V1__initial_schema.sql`: initial schema.
- `backend/src/main/java/com/joker/llmprovider/core/transform/*`: request/response JSON and header rule engine.
- `backend/src/main/java/com/joker/llmprovider/core/usage/*`: configurable usage extraction.
- `backend/src/main/java/com/joker/llmprovider/core/http/*`: OkHttp wrapper contracts and implementation.
- `backend/src/main/java/com/joker/llmprovider/core/invocation/*`: invocation context and metrics.
- `backend/src/test/java/com/joker/llmprovider/core/transform/*`: rule engine tests.
- `backend/src/test/java/com/joker/llmprovider/core/usage/*`: usage extractor tests.
- `frontend/provider-console/*`: React/Vite management console scaffold.

## Tasks

### Task 1: Backend Maven Skeleton

- [x] Create `backend/pom.xml` with Spring Boot 4.1.0, Java 21, Web, Security, Validation, JPA, Flyway, H2, PostgreSQL, OkHttp, Jackson, JSONPath, and test dependencies.
- [x] Create Spring Boot entrypoint.
- [x] Create default `application.yml`.

### Task 2: Initial Schema

- [x] Create Flyway migration for users, roles, providers, models, API keys, transform rules, usage rules, and invocation logs.

### Task 3: Request and Response Rule Engine

- [x] Write tests for JSON body transformation.
- [x] Write tests for header transformation.
- [x] Implement JSON Pointer based transformations.
- [x] Implement header transformations and context variable substitution.

### Task 4: Usage Extraction

- [x] Write tests for JSONPath usage extraction.
- [x] Implement configurable usage extraction for non-streaming response bodies.

### Task 5: OkHttp Client Abstraction

- [x] Create `ModelHttpClient` contracts for sync, async, and stream calls.
- [x] Implement OkHttp-based client.

### Task 6: Frontend Scaffold

- [x] Create React/Vite scaffold files.
- [x] Create a first management console shell with navigation placeholders.

### Later Tasks

- [ ] Implement JWT login and root bootstrap persistence.
- [ ] Implement API key create/list/disable flows.
- [ ] Implement provider/model CRUD APIs.
- [ ] Implement gateway protocol controllers.
- [ ] Implement provider adapters for OpenAI-compatible, Doubao Responses, Anthropic Messages, and Custom HTTP.
- [ ] Add full frontend pages and browser verification.

