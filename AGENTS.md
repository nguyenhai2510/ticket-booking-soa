# Repository Guidelines

## Project Structure & Architecture

This is a Java 17 Spring Boot microservices application with a React, TypeScript, and Vite frontend. `eureka-server/` provides discovery, `api-gateway/` routes requests, and `user-service/`, `event-service/`, and `booking-service/` own their respective PostgreSQL databases. Each backend module has its own `pom.xml`, Maven wrapper, `src/main/`, and `src/test/java/`. The frontend lives in `frontend/src/`; static assets are in `frontend/public/` and `frontend/src/assets/`. Database initialization is in `init-scripts/`, and architecture notes are in `docs/`.

Route client requests through the gateway. Use Eureka service names and load-balanced clients for inter-service calls; do not access another service's database directly. Define gateway routes with Java `RouterFunction` beans.

## Build, Test & Development Commands

- `docker compose -f docker-compose.db.yml up -d`: start local PostgreSQL and initialize the three databases on a fresh volume.
- From each backend module, run `./mvnw spring-boot:run` to start it, `./mvnw test` to run tests, or `./mvnw clean package -DskipTests` to build. On Windows, use `.\mvnw.cmd`.
- Start Eureka first, then the three services and the gateway. Default ports are 8761, 8081–8083, and 8080 respectively.
- In `frontend/`, run `npm install`, `npm run dev`, `npm run build`, or `npm run lint` for installation, development, production build, and linting.

Use Node.js 22.13+ or a compatible newer version. See `README.md` for full setup and `DEPLOYMENT.md` for production.

## Coding Style & Naming

Follow the surrounding module's indentation and formatting. Use PascalCase for Java classes and React components, camelCase for methods, variables, and hooks, and existing package and directory patterns. Keep backend code in its established `controller`, `service`, `repository`, `entity`, and `dto` packages. Run `./mvnw spring-javaformat:apply` in modules configured with the formatter; use the frontend ESLint configuration for linting.

## Testing & Contributions

Backend tests use Spring Boot's test infrastructure and live under `src/test/java/`; name test classes `*Tests.java`. Run tests for affected modules, with PostgreSQL available when needed. No coverage threshold or frontend test script is currently specified; run frontend build and lint for relevant changes.

Recent commits commonly use `feat:`, `fix:`, and `chore:` prefixes. Write concise, imperative commit subjects. Pull requests should describe the change and validation, link relevant issues, and include screenshots for visible UI changes.

## Configuration

Keep secrets out of commits and use environment variables for deployment-specific settings. Local database defaults are development-only. See `CLAUDE.md` and the relevant `.claude/rules/` files for additional module guidance.

## Session Handoff

At the start of every project work session, read the root `HANDOFF.md` and the user's latest request. Verify the current branch, commit and working tree, then check `plan.md` and the relevant GitHub issues when available; reconcile differences against current evidence. The handoff's next steps are recommendations and do not override the user's latest request.

When the user ends a session, and at meaningful interruption or handover points, update the root `HANDOFF.md` in Vietnamese as the latest snapshot, using the agreed sections and clearly distinguishing verified results, simulations, pending work, prior local changes and GitHub synchronization. Do not include credentials, OTPs, tokens, API keys or real bank account numbers. Preserve unrelated work. Commit or push only within existing authorization; if not synchronized, state that in the handoff. The project skill `.agents/skills/session-handoff/SKILL.md` provides the handoff workflow.
