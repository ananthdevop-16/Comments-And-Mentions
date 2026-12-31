# Comments & Mentions — Testing Guide

## Architecture & Tools

- **Backend Unit Tests:** JUnit 5, Mockito (`@ExtendWith(MockitoExtension.class)`), AssertJ, Maven Surefire (`*Test.java`, `*Tests.java`).
- **Backend Integration Tests:** `@SpringBootTest`, `MockMvc` with real Spring Security, Testcontainers (`mysql:8.4`, `rabbitmq:4.0-management`), GreenMail SMTP, Awaitility, Maven Failsafe (`*IT.java`).
- **Backend Coverage & Mutation:** JaCoCo `0.8.12` (90% minimum line coverage enforced; actual **91.05%**), PIT `1.17.4` / `pitest-junit5-plugin:1.2.2` (80% minimum service-layer mutation score enforced; actual **80%**).
- **Frontend E2E Tests:** Playwright (`@playwright/test`, Chromium), isolated Docker Compose (`docker-compose.e2e.yml` with MySQL `3308`, RabbitMQ `5673`, Mailpit `1026`/`8026`), `e2e` Spring Boot profile.

## Backend Commands

```powershell
cd server
.\mvnw.cmd clean verify
.\mvnw.cmd test-compile org.pitest:pitest-maven:mutationCoverage
```

- **JaCoCo Report:** `server/target/site/jacoco/index.html`
- **PIT Report:** `server/target/pit-reports/index.html`

## Frontend & E2E Commands

```powershell
docker compose -f docker-compose.e2e.yml up -d --wait
powershell -ExecutionPolicy Bypass -File e2e-run.ps1
docker compose -f docker-compose.e2e.yml down -v
```

- **Frontend Checks:** `cd client && npx tsc -b && npm run lint && npm run build`
- **Playwright Reports:** `client/playwright-report-run1/index.html`, `run2`, `run3`
