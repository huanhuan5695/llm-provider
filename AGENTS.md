# Repository Guidelines

## Project Structure & Module Organization

This repository contains a multi-protocol LLM provider management platform. The backend lives in `backend/` and uses Java 21, Spring Boot, Maven, Flyway, MyBatis Plus, OkHttp, and H2/PostgreSQL. Backend source is under `backend/src/main/java/com/joker/llmprovider/`, tests are under `backend/src/test/java/com/joker/llmprovider/`, configuration is in `backend/src/main/resources/application.yml`, and migrations are in `backend/src/main/resources/db/migration/`.

The frontend management console lives in `frontend/provider-console/` and uses React, TypeScript, and Vite. Main UI code is in `frontend/provider-console/src/main.tsx`; shared styling is in `frontend/provider-console/src/styles.css`. Product and implementation notes live in `docs/`.

## Build, Test, and Development Commands

- `cd backend && ./mvnw test`: run backend unit and context tests.
- `cd backend && ./mvnw spring-boot:run`: start the Spring Boot API locally.
- `cd frontend/provider-console && npm install`: install frontend dependencies.
- `cd frontend/provider-console && npm run dev`: start the Vite dev server.
- `cd frontend/provider-console && npm run build`: type-check and build the frontend.
- `cd frontend/provider-console && npm run preview`: preview the production build.

## Coding Style & Naming Conventions

Use package names under `com.joker.llmprovider` and keep backend modules grouped by domain, such as `core/transform`, `core/usage`, `admin/user`, and `config`. Java uses 4-space indentation, explicit imports, `PascalCase` classes, `camelCase` methods/fields, and descriptive enum constants. Prefer immutable values, records, and small services where they fit.

TypeScript uses single quotes, semicolons, 2-space indentation, `PascalCase` for component/type names, and `camelCase` for functions and variables. Keep CSS selectors purposeful and colocate broad UI styling in `src/styles.css`.

## Testing Guidelines

Backend tests use JUnit 5 and AssertJ via Spring Boot Test. Name test classes `*Test` and test methods by behavior, for example `overridesAppendsAndRemovesHeadersWithContextVariables`. Add focused tests for transformation, usage extraction, HTTP client behavior, security, and persistence changes.

The frontend currently has no test script. For UI changes, run `npm run build` at minimum and add a test tool before introducing complex client behavior.

## Commit & Pull Request Guidelines

This repository has no committed history yet, so use a simple Conventional Commits style: `feat: add provider routing`, `fix: validate transform rules`, or `docs: update setup notes`.

Pull requests should include a concise summary, linked issue or task when available, test/build results, and screenshots for visible console changes. Call out database migrations, configuration changes, and any new required environment variables.

## Security & Configuration Tips

Do not commit provider secrets, API keys, local databases, or generated build output. Keep environment-specific values outside source control and document required configuration in `README.md` or `docs/`.
