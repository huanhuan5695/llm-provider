# llm-provider

Model management platform for multi-protocol LLM provider routing.

## Stack

- Backend: Java 21, Spring Boot 4.1.0, Maven, OkHttp, Flyway, H2 by default.
- Frontend: React, TypeScript, Vite.

## Backend

The backend lives in `backend`.

```bash
cd backend
mvn test
mvn spring-boot:run
```

This workspace currently does not include Maven Wrapper files because dependency download was not run in this session. Generate wrapper files later with:

```bash
mvn -N wrapper:wrapper
```

## Frontend

The management console scaffold lives in `frontend/provider-console`.

```bash
cd frontend/provider-console
npm install
npm run dev
```

