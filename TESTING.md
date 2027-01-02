# Comments & Mentions testing guide

Use this guide to select a test, reproduce a result and understand what each environment proves. For a full local evaluation, follow the [execution checklist](#execution-checklist). For evidence already available, see [results and evidence](#results-and-evidence).

## Contents

1. [Testing architecture](#testing-architecture)
2. [Manual API testing](#manual-api-testing)
3. [Unit tests](#unit-tests)
4. [Integration tests](#integration-tests)
5. [Testcontainers and isolation](#testcontainers-and-isolation)
6. [Email verification](#email-verification)
7. [JaCoCo coverage](#jacoco-coverage)
8. [PIT mutation testing](#pit-mutation-testing)
9. [Playwright browser tests](#playwright-browser-tests)
10. [Bulk dataset](#bulk-dataset)
11. [Performance testing](#performance-testing)
12. [Frontend validation](#frontend-validation)
13. [GitHub Actions](#github-actions)
14. [Execution checklist](#execution-checklist)
15. [Results and evidence](#results-and-evidence)
16. [Troubleshooting and gaps](#troubleshooting-and-gaps)

## Testing architecture

Start with isolated decisions, then verify persistence and messaging across real boundaries. Browser tests cover user-visible behavior. Bulk fixtures and k6 exercise large reads separately from email delivery.

```mermaid
flowchart TD
    Maven[Maven wrapper] --> Unit[Surefire: Jupiter and Mockito]
    Maven --> IT[Failsafe: Spring Boot and MockMvc]
    Unit --> Coverage[JaCoCo merged coverage]
    IT --> Coverage
    PIT[PIT] --> Service[Service classes and selected unit tests]
    IT --> TC[Testcontainers MySQL and RabbitMQ]
    IT --> GM[GreenMail SMTP for pipeline tests]
    PW[Playwright Chromium] --> UI[React and Vite]
    PW --> Mocks[Intercepted browser fixtures]
    UI --> E2E[Spring Boot e2e profile]
    Postman[Manual API checks] --> E2E
    E2E --> Stack[Dedicated MySQL, RabbitMQ and Mailpit]
    K6[k6 read workloads] --> Bulk[Spring Boot bulk profile]
    Bulk --> Seed[(Isolated seeded MySQL)]
```

| Technique | Tools | Question answered |
|---|---|---|
| Static checks and packaging | ESLint, TypeScript, Vite | Do source rules, types and the production build pass? |
| Unit | JUnit Jupiter, Mockito, AssertJ | Does a decision produce the correct state, return value and collaborator calls? |
| API and persistence | MockMvc, Spring Security, Hibernate, Testcontainers | Do requests enforce contracts against real MySQL and transaction boundaries? |
| Delivery | RabbitMQ, GreenMail, Awaitility, Mailpit | Does an eligible notification reach SMTP and transition to SENT? |
| Structural quality | JaCoCo and PIT | Which lines and branches ran, and which intentional changes escaped assertions? |
| Browser and exploratory | Playwright Chromium, Postman, browser developer tools | Do real workflows and deliberately simulated failures behave correctly? |
| Scale | SQL fixtures, verification queries and k6 | Are wide and deep threads intact, and how do read latency and errors change under load? |

**Command conventions.** Use PowerShell 7.4+, Git, JDK 21, Node.js 22 with npm and Docker Desktop running Linux containers. Start each independent block at the repository root unless it continues an earlier session. The Maven wrapper downloads Maven. OpenSSL is needed by the Windows E2E runner. Install k6 only for performance work. Stop on any unexpected nonzero exit code.

| Environment | API / browser | MySQL | RabbitMQ / management | SMTP / inbox |
|---|---|---|---|---|
| JVM integration | In-process MockMvc | Dynamic | Dynamic | GreenMail dynamic for pipeline |
| E2E | 8080 / 5174 | 3308 | 5673 / 15673 | 1026 / 8026 |
| Bulk | 18081 / optional 5173 | 3310 | Disabled | Isolated |
| Development reference | 8080 / 5173 | 3307 | 5672 / 15672 | 1025 / 8025 |

Use disposable E2E data for manual writes. Stop the development API first because it shares port 8080. Never point tests at development storage. Start a fresh E2E environment after manual changes before measuring repeatability.

## Manual API testing

No exported Postman collection was found. Use the [API reference](README.md#api-reference) and [standalone E2E setup](#standalone-browser-session). For API-only checks start Compose and the E2E backend. Confirm [health](http://localhost:8080/actuator/health) and the `e2e` profile in startup logs before writing.

1. In Postman create a local environment with `baseUrl=http://localhost:8080`. Store fixture credentials privately using the accounts provisioned by `E2eDataSeeder`. Keep authorization values out of shared exports, logs and screenshots.
2. Send `POST {{baseUrl}}/api/auth/login` with No Auth and JSON `{"username":"{{username}}","password":"{{password}}"}`. Expect 200, `accessToken`, `tokenType` and `expiresIn`. Try invalid credentials (401) and blank fields (400).
3. Set collection Bearer authorization to the local access token. Keep separate USER and ADMIN sessions. Verify the current role with `GET /api/users/me`. All paths below follow `{{baseUrl}}`. Use `Content-Type: application/json` for JSON bodies.
4. Save IDs and versions from actual responses. For each new comment or reply supply a fresh `Idempotency-Key` such as a generated UUID. Save the value before replaying a request. A dynamically regenerated key cannot test replay.

| Exercise | Request and input | Expected checks |
|---|---|---|
| Permissions | Read `/api/users/me` without a token, then `/api/notifications` as USER and ADMIN | 401, 403 and 200 respectively |
| Tasks | GET `/api/items?page=0&size=5` then `/api/items/TASK/{itemId}` | Select the seeded task, compare ID and count. An absent task returns 404. |
| Suggestions | GET `/api/users?q=bo&page=0&size=10` | Inspect matching accounts and paging. Try a query with no match and size 0. |
| Resolution | POST `/api/users/resolve` with `{"usernames":["bob","bob","unknown_fixture"]}` | Existing names resolve once. An empty list returns 400. |
| Create as ADMIN | POST `/api/items/TASK/{itemId}/comments` with `{"body":"Review @bob @bob"}` | 201 with ID, null parent and one resolved recipient. Blank text or missing key returns 400. |
| Replay | Repeat the same create with the same key, then change the body under that key | Same 201 ID and one persisted comment, then 409. Check history for duplicate delivery rows. |
| Nest and read | POST to the same path with `{"body":"Reply","parentId":42}` using the real parent ID. Reply again to that reply. GET `/api/comments/{id}` and `/api/comments/{id}/root-thread?itemType=TASK&itemId={itemId}` | Both reads reveal the ancestor chain. Check the paged comments endpoint. Try a deleted parent (400) or mismatched task for root lookup (404). |
| Edit | PUT `/api/comments/{id}` with `{"body":"Updated @bob","version":0}` using the current version | 200. Change the text again with the old version (409). Another user receives 403. |
| History | GET `/api/notifications?status=SENT&userId={recipientId}&page=0&size=5` | Check recipient, order, attempts and page metadata. Remove status to see other states. |
| Statistics | GET `/api/notifications/statistics?userId={recipientId}` | Compare status sum to unpaged total. Check zero matches and invalid user ID 0 (400). |
| Template | GET then PUT `/api/notification-templates/by-name/MENTION_EMAIL` or `/api/notification-templates/{id}` | Save the original subject and body, test the example below, send a fresh mention, then restore both. Unsupported placeholders or a multiline subject return 400. |
| Retry | POST `/api/notifications/{notificationId}/retry` as ADMIN with no body | Eligible FAILED returns empty 202. Expect 404 for absent, 409 for SENT or QUEUED, 422 for ineligible and 403 for USER. Verify eventual outcome separately. |
| Soft delete | DELETE `/api/comments/{id}` as another user then as owner | 403 then 204. Re-read the thread and verify `[deleted]` with descendants retained. |

Example template update

```json
{"subject":"{{author}} mentioned you on {{itemTitle}}","body":"{{snippet}}\n\n{{link}}"}
```

Apply `from` and `to` as UTC instants to history and statistics. Test a row exactly at the inclusive start and one at the exclusive end. Equal or reversed bounds return 400. Statistics ignore paging and status. Calculate sent and failed percentages against all matching rows including queued, with zero for empty results. Inspect error `status`, `message` and field-level `errors` where supplied.

## Unit tests

[Surefire configuration](server/pom.xml) includes `*Test.java` and `*Tests.java` and excludes `*IT.java`. The Spring Boot test dependencies provide JUnit Jupiter 6.1.3, Mockito 5.24.0 and AssertJ. Jupiter supports the JUnit 5 programming model used by the suites. No running application or Docker stack is required for this stage.

| Module under [test sources](server/src/test/java/com/comments/server) | Classes | Main assertions |
|---|---|---|
| Identity and lookup | `AuthServiceTest`, `JwtServiceTest`, `UserServiceTest`, `ItemServiceTest` | Login, token construction, searches, paging and item responses |
| Discussion | `CommentServiceTest`, `MentionServiceTest` | Thread assembly, ownership and mutation rules, mention synchronization |
| Notifications | `NotificationServiceTest`, `NotificationHistoryServiceTest` | Deduplication, cancellation, retry lock order, reset and eligibility, filters, aggregate counts and percentages |
| Email | `EmailServiceTest`, `EmailTemplateServiceTest`, `NotificationTemplateServiceTest`, `EmailWorkerServiceTest` | Message construction, rendering, template validation, skipped work, success and failure transitions |
| Security | `AppUserJwtConverterTest`, `CurrentUserTest`, `CustomUserDetailsServiceTest`, `CustomAuthenticationEntryPointTest`, `CustomAccessDeniedHandlerTest` | Principal and authority resolution, login lookup, 401 and 403 handling |
| Utility | `MentionParserTest`, `TemplateRendererTest` | Handle extraction and placeholder rules |
| AMQP | `NotificationPublisherTest`, `RabbitMQPublisherCallbacksTest`, `NotificationConsumerTest` | Publisher interaction, broker callbacks and delegation to the worker |
| Events and recovery | `NotificationRetryEventListenerTest`, `NotificationRecoverySchedulerTest` | Delayed retry publication and republishing stale queued records |
| Errors and fixtures | `GlobalExceptionalHandlerTest`, `E2eDataSeederTest` | Exception-to-status mapping and seed behavior |

Mockito extension tests inject mock collaborators or construct services directly. Stubbed repository results select success and failure paths. AssertJ checks returned data and mutated entities. Mockito verification checks call order, counts, event arguments and operations that must never happen. For example, a duplicate worker delivery during the retry delay must consume no additional attempt. The retry service must lock the comment before the notification.

**Idempotency gap.** Create requests in integration tests use generated keys. A dedicated idempotency service suite, concurrent same-key creation, payload mismatch and expiry cleanup tests were not found. Use the manual replay checks above. Concurrent notification retry exercises a different mechanism.

```powershell
Push-Location server
.\mvnw.cmd test
.\mvnw.cmd "-Dtest=EmailWorkerServiceTest" test
.\mvnw.cmd "-Dtest=NotificationServiceTest,NotificationHistoryServiceTest" test
Pop-Location
```

The first command runs all unit tests. The other two are optional selectors. Read `server/target/surefire-reports/TEST-*.xml` for counts and the adjacent text files for failures.

## Integration tests

[AbstractIntegrationTest](server/src/test/java/com/comments/server/AbstractIntegrationTest.java) starts a Spring application context with `@SpringBootTest`, `@AutoConfigureMockMvc` and the `test` profile. MockMvc exercises request mapping, validation and real security filters in process. Helpers persist accounts, tasks and templates, then log in through the API. Tests can compare JSON assertions with repository state.

| Failsafe class | Behavior exercised |
|---|---|
| `ServerApplicationIT` | Context startup and serialization of a page containing 500 reply levels |
| `AuthControllerIT` | Valid bearer login, wrong password, missing account and blank fields |
| `UserAndItemControllerIT` | Current user, absent or invalid token, search, pagination, empty results and comment counts |
| `CommentControllerIT` | Root and reply persistence, mentions, invalid bodies, missing tasks, invalid parents, ownership, stale versions and soft deletion |
| `NotificationControllerIT` | Recipient and status filters, non-admin rejection |
| `NotificationStatisticsIT` | Admin access, zeros, counts beyond one page, recipient and half-open UTC bounds, invalid filters |
| `NotificationTemplateControllerIT` | Read and update by ID and name, validation and access control |
| `NotificationRetryIT` | Concurrent submissions, publication after commit, rollback without publication, authorization, missing rows, SENT and QUEUED conflicts, deleted comment, removed mention, self-mention and missing email |
| `NotificationPipelineIT` | Real RabbitMQ and SMTP for new mention, administrator retry and scheduler recovery |

```powershell
docker info
Push-Location server
.\mvnw.cmd clean verify
Pop-Location
```

For diagnosis select individual Failsafe classes. These commands also run Surefire. A narrowed run may fail the aggregate coverage gate even when the selected tests pass. Run full `clean verify` before recording results.

```powershell
Push-Location server
.\mvnw.cmd "-Dit.test=NotificationPipelineIT" verify
.\mvnw.cmd "-Dit.test=NotificationRetryIT,NotificationStatisticsIT" verify
Pop-Location
```

Failsafe selects `*IT.java` during `integration-test` and evaluates failures during `verify`. Inspect `server/target/failsafe-reports/TEST-*.xml` and `failsafe-summary.xml`. Invoking only the integration-test phase misses final verification.

## Testcontainers and isolation

- Testcontainers 2.0.5 requires a reachable Docker daemon, permission to pull images and sufficient memory. No development Compose startup is required.
- The base class starts static `mysql:8.4` and `rabbitmq:4.0-management` containers in a JVM initializer. RabbitMQ has a two-minute startup timeout. The containers are shared within that JVM. Testcontainers normally removes them when the JVM exits.
- `@DynamicPropertySource` injects JDBC URL and credentials, RabbitMQ host, mapped AMQP port and credentials, and temporary RSA key locations. The test pair is generated in a temporary directory for deletion on JVM exit.
- [application-test.properties](server/src/test/resources/application-test.properties) uses Hibernate `update`, a test issuer, one-hour JWT lifetime and disabled mail health checks. This exercises Hibernate-created tables. Run the SQL verification separately to check the shipped schema and seed.
- Before each case the base deletes notifications, mentions, comments, items, templates and users in dependency order. This cleanup does not explicitly delete idempotency records or reset generated IDs. Use unique keys and fixture IDs returned by repositories.
- The base class disables notification consumption and imports `TestMailConfig` for a mocked mail sender. `NotificationRetryIT` also replaces the publisher with a Mockito bean to observe commit and rollback behavior. The pipeline class calls the shared property registration directly, enables consumption and provides its own cleanup and real SMTP endpoint.

While Maven runs, use another terminal to observe ephemeral names and mapped ports.

```powershell
docker ps --format "table {{.Names}}\t{{.Image}}\t{{.Ports}}"
docker ps --filter "ancestor=mysql:8.4"
docker ps --filter "ancestor=rabbitmq:4.0-management"
```

Avoid stopping shared containers mid-suite. After an interrupted run check ownership before removing leftovers.

## Email verification

### Automated SMTP assertions

[NotificationPipelineIT](server/src/test/java/com/comments/server/NotificationPipelineIT.java) starts GreenMail 2.1.2 on a dynamic SMTP port with authentication disabled. Spring receives the local host and actual port. The test purges mailboxes before each case and stops GreenMail in `@AfterAll`.

The comment case posts duplicate and self-mentions. Awaitility waits up to 15 seconds for one message to the intended recipient, the expected subject, comment text, a task link fragment and one SENT row. Parameterized manual and recovery cases check the recipient and body, a single row, zero attempts, cleared error and a send timestamp. Recovery is invoked explicitly, so the test does not wait for the scheduler interval.

### Manual failure and recovery

Use the [E2E stack](docker-compose.e2e.yml) and [Mailpit inbox](http://localhost:8026). Development Mailpit lives at [localhost:8025](http://localhost:8025) in [development Compose](docker-compose.yml). Keep these exercises on E2E.

1. Mention `@bob` as admin with a unique marker. Check the recipient, rendered subject, snippet and link containing the correct task and `commentId`. Open the link in a signed-in browser and confirm focus. SENT indicates SMTP acceptance.
2. With the standalone E2E API running, stop the E2E SMTP service only.

```powershell
docker compose -f docker-compose.e2e.yml stop mailpit-e2e
```

3. Create a fresh mention. Watch history for the failed-attempt counter and last error. The first two SMTP failures leave the row QUEUED. Retry messages wait 30 seconds before returning to the main queue. The third failure marks FAILED. Health may show DOWN while SMTP is offline.
4. Restore the service, confirm manual retry and check that the same row eventually reaches SENT. The API acknowledges queueing with 202. A transient QUEUED state may be too short to see.

```powershell
docker compose -f docker-compose.e2e.yml start mailpit-e2e
```

5. To demonstrate automatic retry separately, restore SMTP after the first failure on another new comment. Leave the retry button untouched. The recovery scheduler also scans stale QUEUED rows, with default 30-second initial and fixed delays, a 60-second age cutoff and a batch limit of 100. FAILED rows require intervention.

## JaCoCo coverage

[JaCoCo 0.8.12](server/pom.xml) attaches agents for unit and integration runs. The post-integration phase merges `*.exec` from the target directory. Use a clean run to avoid mixing old data with new results.

```powershell
Push-Location server
.\mvnw.cmd clean verify
Pop-Location
Invoke-Item .\server\target\site\jacoco\index.html
```

| Under `server/target/` | Evidence |
|---|---|
| `jacoco.exec` and `jacoco-it.exec` | Unit and integration execution data |
| `jacoco-merged.exec` | Combined input to report and check |
| `site/jacoco/index.html`, `site/jacoco/jacoco.csv`, `site/jacoco/jacoco.xml` | Package and class drill-down, tabular totals and machine-readable counters |

The `verify` check requires bundle `LINE` covered ratio **≥0.80**. A lower value fails Maven. For the total, sum covered lines across classes and divide by covered plus missed. Branch coverage measures exercised outcomes of decisions. Inspect partially covered branches even on executed lines. No separate branch minimum is configured.

## PIT mutation testing

PIT 1.17.4 with `pitest-junit5-plugin` 1.2.2 changes compiled service code and reruns selected tests. The POM targets `com.comments.server.Service.*` and tests matching `com.comments.server.Service.*Test`. Keep package capitalization. PIT runs as a separate command after verification.

```powershell
Push-Location server
.\mvnw.cmd test-compile org.pitest:pitest-maven:mutationCoverage
Pop-Location
Invoke-Item .\server\target\pit-reports\index.html
```

The **65%** mutation threshold can fail the PIT goal. Timestamped directories are disabled. Inspect `server/target/pit-reports/mutations.xml` for each changed method, line and outcome. Preserve reports before another run or Maven clean.

| Outcome | Action |
|---|---|
| KILLED | A test detected the behavioral change. Check that the failing assertion expresses the intended rule. |
| SURVIVED | The line ran without detection. Add boundary examples, negative assertions or verification of saved state and dispatched events. Check for equivalent mutations first. |
| NO_COVERAGE | No selected test exercised the mutation. Add a focused service test, especially when only API tests currently cover the path. |

Mutation coverage uses detected mutations over all generated mutations. Test strength uses detected mutations over covered mutations. In the inspected report the only detected outcome was KILLED. See [measured results](#results-and-evidence) for both denominators.

## Playwright browser tests

[Playwright 1.66.1 configuration](client/playwright.config.ts) discovers `client/e2e`, runs Desktop Chromium with one worker, disables full parallelism, uses zero retries and forbids focused tests in CI. The default origin is port 5173. Set `E2E_BASE_URL` explicitly to use 5174.

### Prepare the isolated environment

```powershell
docker info
openssl version
docker compose -f docker-compose.e2e.yml up -d --wait
docker compose -f docker-compose.e2e.yml ps
Push-Location client
npm ci
npx playwright install chromium
npx playwright test --list
Pop-Location
$env:VITE_API_BASE_URL = '/api'
```

| Compose service | Container | Role |
|---|---|---|
| `mysql-e2e` | `comments-mysql-e2e` | MySQL 8.4, database `comments_mentions_e2e` |
| `rabbitmq-e2e` | `comments-rabbitmq-e2e` | RabbitMQ 4 with management |
| `mailpit-e2e` | `comments-mailpit-e2e` | Captured SMTP and inbox API |

[application-e2e.properties](server/src/main/resources/application-e2e.properties) selects these services, enables the consumer and points email links at 5174. Hibernate updates the schema. `E2eDataSeeder` conditionally creates admin and bob accounts, a task, the mention template and SENT/FAILED history fixtures. A seeded failure can be ineligible because the mention is missing. The dashboard spec uses Docker to arrange additional eligible data. Keep the Docker CLI available during browser tests.

### Windows repeatability run

After preparation, in the same terminal run

```powershell
.\e2e-run.ps1
```

[e2e-run.ps1](e2e-run.ps1) creates or reuses temporary RSA files under `$env:TEMP\e2e-jwt-keys`, starts Maven and Vite, waits for readiness, sets the browser origin and executes the suite **three consecutive times**. It stops on a failed run and attempts to stop launched processes in cleanup. Compose remains under your control. The script sets a numbered report directory for each run. Check timestamps before attributing a report to a run.

### Standalone browser session

For one run, headed mode, debugging or Postman, start the E2E services using the preparation block above. Leave the automated runner stopped. Start the API in a dedicated terminal. The key paths are set for that shell and the temporary files persist for reuse.

```powershell
$keyDir = Join-Path $env:TEMP 'e2e-jwt-keys'
New-Item -ItemType Directory -Force -Path $keyDir | Out-Null
$priv = Join-Path $keyDir 'private.pem'
$pub = Join-Path $keyDir 'public.pem'
if (!(Test-Path $priv) -and !(Test-Path $pub)) {
    openssl genpkey -algorithm RSA -out $priv -pkeyopt rsa_keygen_bits:2048
    if ($LASTEXITCODE -ne 0) { throw 'RSA generation failed' }
    openssl rsa -pubout -in $priv -out $pub
}
if (!(Test-Path $priv) -or !(Test-Path $pub)) { throw 'Incomplete E2E key pair' }
$env:JWT_PRIVATE_KEY = ([uri]$priv).AbsoluteUri
$env:JWT_PUBLIC_KEY = ([uri]$pub).AbsoluteUri
Set-Location server
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=e2e"
```

In a second terminal start the frontend.

```powershell
Set-Location client
$env:VITE_API_BASE_URL = '/api'
npm run dev -- --port 5174 --strictPort
```

In a third terminal choose one test command at a time.

```powershell
Set-Location client
$env:E2E_BASE_URL = 'http://localhost:5174'
Remove-Item Env:PLAYWRIGHT_HTML_OUTPUT_DIR -ErrorAction SilentlyContinue
npx playwright test
npx playwright test --headed
npx playwright test e2e/notification-dashboard.spec.ts --debug
npx playwright test e2e/incremental-replies.spec.ts
```

### Scenario inventory

| [Spec](client/e2e) | Cases | Evidence |
|---|---:|---|
| `smoke.spec.ts` | 1 | Real login, protected navigation and logout |
| `notification-flow.spec.ts` | 1 | Real template update, unique mention, Mailpit polling and SENT history |
| `history-filters.spec.ts` | 2 | Status filtering, clear, URL state and empty QUEUED result |
| `notification-dashboard.spec.ts` | 7 | Three real scenarios check USER denial, API card values, pagination, date and recipient filters, cancel, ineligible retry and a successful retry through RabbitMQ to Mailpit. Four intercepted scenarios cover final polling on a SENT-only page and 404, 409 and 500 retry failures with duplicate prevention. |
| `incremental-replies.spec.ts` | 2 | Intercepted trees verify ordered batches, independent reply controls, remaining counts and a deeply linked path without duplicate nodes. |

The specs use locator assertions and `expect.poll` for asynchronous outcomes. The polling scenario advances Playwright's browser clock. Use these techniques instead of fixed sleeps. The mocked tree tests do not measure the cost of serving or rendering the actual bulk dataset.

### Inspect browser artifacts

```powershell
Set-Location client
npx playwright show-report playwright-report
# After stopping the report server, select a numbered Windows run if present.
npx playwright show-report playwright-report-run1
```

Open `index.html` inside `client/playwright-report/` or `client/playwright-report-run1/` through `run3/`. Screenshots are captured on failure. Videos and traces are retained on failure under `client/test-results/` and linked where available from the report. Open a retained trace from the report or use the following from the repository root.

```powershell
$trace = Get-ChildItem .\client\test-results -Filter trace.zip -Recurse | Select-Object -First 1
if ($trace) {
    Push-Location client
    npx playwright show-trace $trace.FullName
    Pop-Location
}
```

Archive needed evidence before rerunning. Artifacts can contain private application data. Keep them local or sanitize before sharing.

## Bulk dataset

The [bulk Compose project](docker-compose.bulk.yml) owns a separate MySQL volume on `127.0.0.1:3310`. On first initialization it loads the schema and [seed-large.sql](server/src/main/resources/db/seed-large.sql). No broker, SMTP server or running API is needed to seed. **Never run the large seed against the development database.**

Compose uses project `comments-mentions-bulk`, service `bulk-db` and volume `bulk-data`. The generated container name is normally `comments-mentions-bulk-bulk-db-1`. Use the service name in commands because Compose assigns the container name.

### Load and verify

Keep the same local password for subsequent starts. Enter it again at the MySQL prompt.

```powershell
$env:BULK_MYSQL_PASSWORD = Read-Host 'Bulk database password' -MaskInput
docker compose -f docker-compose.bulk.yml up -d --wait
docker compose -f docker-compose.bulk.yml exec bulk-db mysql -ubulk_reader -p comments_mentions -e "source /verify-large.sql"
```

[verify-large.sql](server/src/main/resources/db/verify-large.sql) checks the initial snapshot. Dates span roughly 90 days in UTC and email addresses use the reserved `.invalid` domain.

| Check | Expected before edits |
|---|---:|
| Users / populated tasks | 100 / 500 |
| Root comments / replies | 30,000 / 80,000 |
| Reachable comments | 110,000 |
| Mentions / notifications | 120,000 / 120,000 |
| SENT / FAILED / QUEUED | 108,000 / 12,000 / 0 |
| Direct replies on root 1 | 10,000 |
| Chains 500 replies deep | 10 (roots 2–11) |
| Invalid threads / invalid notifications | 0 / 0 |

### Enable a bulk administrator and run the API

Generated accounts start with password login disabled. First complete the [local environment and RSA setup](README.md#local-development) without loading development data. In the bulk terminal use Python 3 with the Windows `py` launcher and bcrypt to generate a distinct hash and update only `bulk1` in the isolated database. Despite its name, the provisioned database account can update this schema.

```powershell
py -m pip install --user bcrypt
function New-DemoHash {
    $hash = py -c "import bcrypt,getpass; p=getpass.getpass('New demo password: ').encode(); assert 0<len(p)<=72; print(bcrypt.hashpw(p,bcrypt.gensalt(rounds=12)).decode())"
    if ($LASTEXITCODE -ne 0 -or $hash.Length -ne 60) { throw 'Hash generation failed' }
    return $hash
}
$bulkHash = New-DemoHash
"UPDATE app_user SET password_hash='$bulkHash' WHERE username='bulk1';" |
    docker compose -f docker-compose.bulk.yml exec -T bulk-db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -ubulk_reader comments_mentions'
if ($LASTEXITCODE -ne 0) { throw 'Bulk admin update failed' }
Remove-Variable bulkHash
Set-Location server
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=bulk"
```

Use the development JWT configuration and keys. Start with the [bulk profile](server/src/main/resources/application-bulk.properties) alone. It isolates SMTP and disables notification publishing, consumption and recovery. New queued notifications stay queued. The API still allows writes, so use reads to preserve the snapshot.

### Demonstrate large discussions

Stop the standard Vite process. In a separate terminal after `npm ci` in the client, override the development proxy for this process only.

```powershell
Set-Location client
$env:VITE_API_BASE_URL = '/api'
node --input-type=module -e "import { createServer } from 'vite'; const s = await createServer({server:{port:5173,strictPort:true,proxy:{'/api':{target:'http://127.0.0.1:18081',changeOrigin:true}}}}); await s.listen(); s.printUrls()"
```

Sign out of any development session and log in as `bulk1`. For direct API calls use `POST http://127.0.0.1:18081/api/auth/login` and send the returned bearer token to the same origin.

| Browser exercise | API comparison |
|---|---|
| Open [task 20](http://localhost:5173/items/task/20) and load another page | `GET /api/items/TASK/20/comments?page=0&size=5` |
| Open [task 1](http://localhost:5173/items/task/1?commentId=1), expand root 1 and show more replies | `GET /api/comments/1` includes all 10,000 direct replies |
| Follow [reply 40500](http://localhost:5173/items/task/2?commentId=40500) to the end of a chain | `GET /api/comments/40500/root-thread?itemType=TASK&itemId=2` resolves root 2 |
| Compare the dashboard to the seed | `GET /api/notifications/statistics` should show 90% sent and 10% failed |

Use browser Network and Performance panels to separate response time from JSON parsing, React rendering and layout. The server JSON write depth limit is 1024 to accommodate the 500-level fixture. This dataset exercises specific shapes and does not establish a general capacity limit.

Stop the bulk backend first. From the root, `docker compose -f docker-compose.bulk.yml down` retains data. Repeating `up -d --wait` reuses it. **Destructive reset only** — `docker compose -f docker-compose.bulk.yml down -v` discards the entire bulk volume. Reinitialize if the first load was interrupted.

## Performance testing

See [k6 instructions](performance-tests/README.md), [runner](performance-tests/run.js) and [request factories](performance-tests/workloads.js). Install the standalone Grafana k6 CLI (local reference v2.4.0). No npm packages or extensions are required. Use the verified bulk seed and an admin account. Setup accepts `JWT` or logs in once using `ADMIN_USERNAME` and `ADMIN_PASSWORD`, then checks the current user. Business requests are GETs. Choose a token lifetime longer than the run.

```powershell
$k6 = 'C:\Program Files\k6\k6.exe'
& $k6 version
$env:BASE_URL = 'http://127.0.0.1:18081'
$env:ADMIN_USERNAME = 'bulk1'
$env:ADMIN_PASSWORD = Read-Host 'Bulk admin password' -MaskInput
& $k6 run --no-usage-report -e WORKLOAD=smoke .\performance-tests\run.js
```

Run the following individually on an isolated environment. Establish a baseline first. For the mixed test change `VUS=1` to 10, 25, 50 and 100 in separate runs, examining errors and saturation before each increase.

```powershell
& $k6 run --no-usage-report -e WORKLOAD=mixed -e VUS=1 -e DURATION=2m .\performance-tests\run.js
& $k6 run --no-usage-report -e WORKLOAD=mixed -e VUS=50 -e DURATION=2m .\performance-tests\run.js
& $k6 run --no-usage-report -e WORKLOAD=wide -e VUS=1 -e DURATION=1m .\performance-tests\run.js
& $k6 run --no-usage-report -e WORKLOAD=deep -e VUS=1 -e DURATION=1m .\performance-tests\run.js
Remove-Item Env:JWT, Env:ADMIN_USERNAME, Env:ADMIN_PASSWORD -ErrorAction SilentlyContinue
```

| Scenario | Requests | Initial latency threshold |
|---|---|---|
| smoke | One VU, one read per operation including both heavy threads | Maximum <20 s per operation |
| mixed | Shuffled 20-request cycles per VU. 20% items, 30% ordinary task comments, 15% mention search, 15% history, 10% history by recipient and status, 10% statistics | p95 <500 ms per operation |
| wide | Full thread for comment 1 | p95 <2,500 ms |
| deep | Root lookup for comment 40500 on task 2, checking the chain | p95 <1,500 ms |

Each endpoint must receive traffic and have an error rate below 1%. The wider budgets account for larger serialized trees. These are starting thresholds for investigation. They are neither measured performance nor project service guarantees. A randomized 0.5–2 second pause models reading time. The terminal summary includes endpoint-tagged `business_latency` (average, median, p95, maximum), `business_requests` (count and throughput) and `business_errors` (status or response-check failures). Smoke samples are too sparse for capacity conclusions.

The default scenario is `smoke` with a two-minute maximum. Other scenarios default to one constant VU for one minute. `BASE_URL` is an origin without `/api`. Use the same shell for both k6 blocks and adjust the executable path if needed. An existing `JWT` overrides username and password. Keep secrets out of CLI arguments. Clear session credentials even after interrupted runs.

| Operation | Request under `/api` |
|---|---|
| Items | `GET /items`, 20 per page |
| Comments | `GET /items/TASK/{id}/comments`, tasks 12–500, five roots per page |
| Mentions | `GET /users?q=bulk{digit}`, ten per page |
| History | `GET /notifications`, 20 per page |
| Filtered | `GET /notifications?status={FAILED or SENT}&userId={id}`, 20 per page |
| Statistics | `GET /notifications/statistics` with count consistency checks |
| Wide and deep | `GET /comments/1` and `GET /comments/40500/root-thread?itemType=TASK&itemId=2` |

Read `http_req_duration` for HTTP timing and `http_reqs` for overall volume and rate, including setup. `http_req_failed` tracks HTTP failures. A 200 with an invalid response can still fail the business check. The custom trends record `response.timings.duration` by endpoint. The summary requests average, median, p95 and maximum. **p90 and p99 are omitted by default.** To request them for a separate baseline run before clearing credentials use

```powershell
& $k6 run --no-usage-report --summary-trend-stats "avg,med,p(90),p(95),p(99),max" -e WORKLOAD=mixed -e VUS=1 -e DURATION=2m .\performance-tests\run.js
```

Compare per-endpoint p95 and error rates at the same duration and dataset. If throughput stops increasing as VUs rise, inspect latency and backend resource saturation. Think time reduces request rate. HTTP timings exclude browser parsing, DOM work and user interaction. No benchmark file is created by default.

## Frontend validation

```powershell
Push-Location client
npm ci
$env:VITE_API_BASE_URL = '/api'
npx tsc -b
npm run lint
npm run build
Pop-Location
```

TypeScript checks project references, ESLint applies source rules and `npm run build` executes `tsc -b && vite build` to produce `client/dist`. Review terminal output and exit codes. These checks cannot determine whether a dialog traps focus or a table clips content.

For runtime evaluation use the standalone browser session. These are manual checks in addition to the Chromium assertions.

- Compare phone, tablet and desktop viewports in light and dark mode. Check long errors, timestamps, dashboard cards, nested replies and table overflow. Verify the retry icon appears only beside FAILED.
- Navigate with Tab and Shift+Tab. Exercise keyboard mention selection and dismissal, inspect accessible names, cancel the confirmation modal and verify focus returns. Test zoom and visible focus indicators.
- Refresh a filtered dashboard URL. Confirm that status cards reset pagination while preserving recipient and date filters. Compare UTC boundaries to the local calendar and check that future dates cannot be chosen.

## GitHub Actions

[ci.yml](.github/workflows/ci.yml) runs on pushes to `main` and `feat/ci-cd` and pull requests into `main`.

| Job | Validation |
|---|---|
| Backend | Check Docker, set up Temurin 21, run Maven clean verify including the JaCoCo check, then PIT with the service mutation gate |
| Frontend | Set up Node 22, install locked dependencies, type-check, lint and build |
| Browser | Wait for backend and frontend, install Chromium with system dependencies, run `bash e2e-run.sh` and collect browser artifacts |

The workflow uses GitHub Actions including `checkout@v6`, `setup-java@v4`, `setup-node@v4` and `upload-artifact@v4`. Report retention is configured for 14 days.

[validation.yml](.github/workflows/validation.yml) covers pushes to all branches and pull requests targeting `main` on open, synchronize, reopen and edit. It checks PR titles and non-merge commit subjects against a Conventional Commit pattern such as `feat(comments): add nested replies`. Supported types are `feat`, `fix`, `docs`, `style`, `refactor`, `perf`, `test`, `build`, `ci`, `chore` and `revert`. Scope and breaking-change `!` are optional. Range checks depend on the base and head commits being available in the checkout.

The [Bash E2E runner](e2e-run.sh) starts Compose, creates temporary keys, launches services and runs `npx playwright test --retries=0` once. Cleanup removes E2E volumes. CI attempts to upload `playwright-e2e-reports` even after failure, including the HTML report, test results and E2E backend, frontend and Docker logs. The Windows three-run check is separate. Neither bulk verification nor k6 appears in these workflows.

## Execution checklist

Use the linked command blocks in order. Keep infrastructure separate. Run focused selectors only when diagnosing a failure. Do not run the Windows and Bash browser runners against the same services simultaneously.

| Step | Action from the repository root | Completion check |
|---|---|---|
| 1 | Check prerequisites below. Start Docker Desktop. Testcontainers starts its own services. | Docker server info is available. |
| 2 | [Run Surefire](#unit-tests) with `.\mvnw.cmd test` inside `server` for quick feedback. | No failures or errors |
| 3 | [Run Failsafe](#integration-tests) via `.\mvnw.cmd clean verify` inside `server`. This also repeats unit tests. | Both XML report directories regenerated |
| 4 | [Inspect JaCoCo](#jacoco-coverage) from that verify run. | Bundle line ratio at least 80% |
| 5 | [Run PIT](#pit-mutation-testing) separately before any further clean. | Score at least 65% |
| 6 | [Check the frontend](#frontend-validation) with locked dependencies. | TypeScript, lint and build exit successfully |
| 7 | [Start the E2E stack](#prepare-the-isolated-environment) and run [the Windows script](#windows-repeatability-run). Stop the stack afterward. | Three complete suites, correct spec inventory, no retries |
| 8 | [Load and verify bulk data](#load-and-verify), enable the isolated admin if necessary and start the bulk backend. | SQL checks match and API reads succeed |
| 9 | [Run k6](#performance-testing) from another terminal, starting with smoke. Increase load only deliberately. | All selected operations represented, errors and latency reviewed |
| 10 | Open reports using the commands below and [browser artifact instructions](#inspect-browser-artifacts). | Record revision, run time, environment, test counts and errors before rerunning |
| 11 | Stop local application processes with Ctrl+C and use the scoped cleanup below. | Unrelated development services and storage remain intact |

```powershell
git rev-parse HEAD
java -version
node --version
npm --version
docker info
docker compose version
openssl version
```

Review the generated evidence in the same checkout.

```powershell
Get-ChildItem .\server\target\surefire-reports\TEST-*.xml
Get-ChildItem .\server\target\failsafe-reports\TEST-*.xml
Invoke-Item .\server\target\site\jacoco\index.html
Invoke-Item .\server\target\pit-reports\index.html
Get-ChildItem .\client\playwright-report*\index.html
```

Use only the cleanup command for the stack you started. E2E services have disposable container state. Run the bulk command in the shell that still holds `BULK_MYSQL_PASSWORD`. Close any temporary test terminals after cleanup.

```powershell
docker compose -f docker-compose.e2e.yml down
docker compose -f docker-compose.bulk.yml down
Remove-Item Env:BULK_MYSQL_PASSWORD, Env:ADMIN_USERNAME, Env:ADMIN_PASSWORD, Env:JWT -ErrorAction SilentlyContinue
Remove-Item Env:JWT_PRIVATE_KEY, Env:JWT_PUBLIC_KEY, Env:E2E_BASE_URL, Env:PLAYWRIGHT_HTML_OUTPUT_DIR -ErrorAction SilentlyContinue
```

## Results and evidence

Local report inspection on **2027-01-02**. Pass and fail describe the listed artifacts only. They do not certify the current working tree. The reports lack a common verified commit ID. No suites or load tests were rerun for this documentation update.

| Category | Count or scope | Target | Latest available evidence | Status | Location |
|---|---|---|---|---|---|
| Unit | 26 classes, 115 tests | Zero failures and errors | 2027-01-02 · 115 passed, 0 skipped | Pass | `server/target/surefire-reports/` |
| Integration | 9 classes, 31 tests | Zero failures and errors | 2027-01-02 · 31 passed, 0 skipped, including the pipeline cases | Pass | `server/target/failsafe-reports/` |
| JaCoCo lines | 1,402 executable lines | ≥80% | 2027-01-02 · 1,243 covered, **88.66%** | Pass | `server/target/site/jacoco/jacoco.csv` |
| JaCoCo branches | 258 outcomes | Informational | 2027-01-02 · 217 covered, **84.11%** | Measured | `server/target/site/jacoco/index.html` |
| PIT services | 232 mutations | ≥65% | 2027-01-02 · 172 killed, 20 survived, 40 uncovered. **74.14%** mutation score, **89.58%** strength (172/192) | Pass | `server/target/pit-reports/mutations.xml` and `index.html` |
| Playwright current inventory | 13 cases in 5 specs | Three consecutive passes locally, one CI run | No full matching report available | Not verified | `client/playwright-report*/index.html` |
| Archived Windows runs | 4 cases per run, 3 specs | Three passes for that subset | 2026-12-31 · 4/4 in each numbered report | Pass for subset | `client/playwright-report-run1/` through `run3/` |
| Archived focused run | 1 notification-flow case | One pass | 2026-12-31 · later report recorded a visibility timeout | Fail for that run | `client/playwright-report/index.html` |
| Frontend static checks | TypeScript, ESLint, Vite | Zero exit codes | No current execution log verified | Not verified | Terminal or CI logs |
| Manual API, responsive and accessibility | Exploratory checks | Expected outcomes above | No retained checklist verified | Not verified | Operator notes |
| Bulk SQL | Initial snapshot | Counts and integrity checks above | Seed expectations only | Not verified | MySQL query output |
| k6 | 8 smoke operations, mixed and two stress scenarios | Per-operation budgets above | No retained benchmark report verified | Not verified | k6 terminal summary |
| Workflow validation | PR titles, commit subjects and CI jobs | All applicable checks pass | Workflow definitions inspected, remote runs unverified | Not verified | GitHub Actions run logs |

Counts come from the XML suite totals including parameterized invocations. Do not add PIT executions to the functional test count. PIT and JaCoCo measure different scopes. Browser counts come from the spec declarations and archived embedded report summaries.

## Troubleshooting and gaps

| Symptom | Investigation and remedy |
|---|---|
| Testcontainers cannot start | Check `docker info` from the Maven terminal, Linux container mode, image access, memory and Docker permissions. Use `docker ps` while tests are running. |
| Unexpected data or database login errors | Check the active profile and mapped port. Verify Compose status and logs. Existing bulk volumes retain initial credentials. Avoid loading SQL over existing data. |
| Consumer receives no work | The normal integration context disables listeners. Use `NotificationPipelineIT` or the E2E profile for delivery. Check the broker and Mailpit services before creating another mention. |
| JWT or authorization failures | Verify key pair locations, issuer, clock, session expiry and role. The E2E accounts differ from bulk accounts. Use an ADMIN token for history and retry. |
| HTTP 409 | For edits reload the version. For creates compare the submission key and body. For retries reload status before attempting again. |
| Maven passes a test but fails verify | Read Failsafe summaries and the merged JaCoCo check. Reproduce with a full clean run before changing tests. |
| PIT reports missing or stale | Execute the PIT goal after compilation and before the next clean. Compare report timestamps and inspect mutations per class. |
| Windows runner fails readiness | Check OpenSSL, ports 8080 and 5174, child process logs and Compose health. Verify the E2E environment rather than reusing a running development server. |
| Browser timeout or intermittent row ordering | Inspect screenshots and trace before rerunning. Check for leftover messages, changed fixture state and competing writers. Locate the specific comment or recipient and poll an observable condition. |
| Bulk seed interrupted | Inspect `docker compose -f docker-compose.bulk.yml logs bulk-db`. Initialization runs only on a fresh volume. Preserve needed data before considering the isolated reset. |
| k6 fails checks despite 200 | Check the selected dataset, admin role, response shape and heavy fixture IDs. A changed or empty snapshot can invalidate payload assertions. |

### Current limitations and next tests

- **Repeatability.** The archived timeout warrants a focused rerun and three full cleanly recorded runs. Available evidence does not establish a consistently flaky test. Assertions against the newest row can be sensitive to concurrent activity.
- **API contracts.** Add dedicated idempotency replay, race, rollback and cleanup tests plus controller tests for batch username resolution, single-item retrieval and wrong-item deep links.
- **Delivery resilience.** Worker tests simulate SMTP exceptions. The GreenMail suite exercises successful sends and explicit recovery. Add a timed broker retry sequence through three SMTP failures, an unroutable publish and recovery after a process interruption.
- **Browser breadth.** Current projects cover desktop Chromium. Add mobile viewports, keyboard and focus regression checks, automated accessibility analysis and other browser engines. Check the complete email link by navigating from actual captured mail.
- **Scale.** Incremental rendering bounds mounted replies, but each selected root can include all descendants in the response. Measure parsing, long tasks and DOM size separately from k6 HTTP latency. The seed and smoke scenario alone cannot demonstrate sustainable throughput.
- **CI history.** The commit validator uses a shallow checkout. If a comparison SHA is unavailable, inspect the checkout history and event range before attributing the error to a commit subject.
