# llm-provider

接入大模型，可以鉴权路由、用户管理和数据整形。

Model management platform for multi-protocol LLM provider routing.

## Stack

- Backend: Java 21, Spring Boot 4.1.0, Maven, OkHttp, Flyway, H2 by default.
- Frontend: React, TypeScript, Vite.

## Backend

The backend lives in `backend`.

```bash
cd backend
./mvnw test
./mvnw spring-boot:run
```

## Frontend

The management console lives in `frontend/provider-console`.

```bash
cd frontend/provider-console
npm install
npm run dev
```
