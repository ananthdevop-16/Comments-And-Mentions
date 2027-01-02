# Comments & Mentions

A task discussion application built with React and Spring Boot. A participant can reply in context, mention a colleague and follow an email link back to the exact comment. Administrators can see which notifications reached SMTP, investigate failures and retry eligible deliveries.

The design addresses three practical problems. A slow mail server should leave comment creation available, a repeated submission should create one comment, and a link into a long discussion should work without paging through every task and thread.

**Start here** · [Run locally](#local-development) · [Try the workflow](#demo) · [Load 110000 comments](#bulk-dataset) · [Run the checks](#testing)

## Contents

1. [Capabilities](#capabilities)
2. [Technology stack](#technology-stack)
3. [System architecture](#system-architecture)
4. [Backend architecture](#backend-architecture)
5. [Frontend architecture](#frontend-architecture)
6. [Database design](#database-design)
7. [Security](#security)
8. [API reference](#api-reference)
9. [Local development](#local-development)
10. [Testing](#testing)
11. [Bulk dataset](#bulk-dataset)
12. [Performance testing](#performance-testing)
13. [Performance decisions](#performance-decisions)
14. [Continuous integration](#continuous-integration)
15. [Repository structure](#repository-structure)
16. [Troubleshooting](#troubleshooting)

## Capabilities

| Audience | What the application supports |
|---|---|
| Signed-in users | Browse paged tasks and comment counts, open a task by ID, view a profile and follow direct thread links. Tasks and accounts are provisioned outside the UI. |
| Participants | Create top-level comments and nested replies, edit or soft-delete their own comments, see pending submissions and resolve stale edits. Admins follow the same ownership rules. |
| Mention authors | Search by username or display name, select with the keyboard, highlight recognized usernames and resolve pasted mentions in batches. |
| Recipients | Receive plain-text email with author, task, snippet and a link to the relevant reply. Self-mentions do not generate email. |
| Administrators | Filter history by recipient, status and date, inspect attempts and errors, confirm a failed delivery retry and view counts and percentages in cards and a donut chart. |
| Template editors (ADMIN) | Edit the mention email subject and body, inspect a live sample preview and receive an unsaved-changes warning. Preview sends no email. |

## Technology stack

Versions come from the [POM](server/pom.xml), Spring dependency management, [wrapper](server/.mvn/wrapper/maven-wrapper.properties), [npm lockfile](client/package-lock.json), Compose manifests and workflows. Floating image tags and local tool versions can change.

| Layer | Technology |
|---|---|
| Runtime | Java 21, Spring Boot 4.2.1, Maven 3.10.2 via Maven Wrapper 3.3.4 |
| Persistence | Spring Data JPA (Spring Data BOM 2026.1.1), Hibernate ORM 7.4.18.Final, MySQL Connector/J 26.10.0, MySQL 8.4 |
| Security | Spring Security 7.2.1, OAuth2 Resource Server, Nimbus JWT, RS256, BCrypt |
| Delivery | Spring AMQP 4.2.1, RabbitMQ `4-management`, Spring Mail, Mailpit `axllent/mailpit:latest` |
| Web | Node.js 22 in CI, npm `ci` (npm version unpinned), React 19.3.1, TypeScript 6.0.3, Vite 8.4.6, React Router DOM 7.18.8 |
| UI and state | Mantine 9.9.3, Zustand 5.1.1, TanStack React Query 5.109.0 |
| JVM testing | JUnit Jupiter 6.1.3, Mockito 5.24.0, Spring Boot Test, MockMvc, Awaitility 4.3.0, Testcontainers 2.0.5, GreenMail JUnit 5 integration 2.1.2 |
| Quality and load | JaCoCo 0.8.12, PIT 1.17.4, PIT JUnit 5 plugin 1.2.2, ESLint 10.17.0, Playwright 1.66.1, k6 v2.4.0 locally |
| Infrastructure | Docker with Linux containers, Compose supporting `up --wait`. Engine and Compose versions are unpinned. GitHub Actions runs on `ubuntu-latest`. |

## System architecture

```mermaid
flowchart LR
    UI[React browser app] -->|JSON and bearer JWT| API[Spring Boot API]
    API -->|JPA transactions| DB[(MySQL)]
    API -->|After commit| PUB[AMQP publisher]
    DB -->|Stale queued rows| REC[Recovery scheduler]
    REC --> PUB
    PUB --> MQ[RabbitMQ]
    MQ -->|Notification ID| W[Email worker]
    W <-->|Check eligibility and record outcome| DB
    W -->|Delayed retry after commit| PUB
    W -->|SMTP| SMTP[Mailpit locally or GreenMail in tests]
    SMTP -.->|Link opened by recipient| UI
```

The API, scheduler, publisher and worker share one Spring Boot application. MySQL holds the authoritative delivery state. RabbitMQ transports IDs so a worker can check the latest comment and mention before sending. The HTTP response does not wait for SMTP. Mailpit captures local mail for inspection.

## Backend architecture

The [Java packages](server/src/main/java/com/comments/server) separate HTTP contracts, transactional work and infrastructure.

| Package | Responsibility |
|---|---|
| `Controller`, `dto/request`, `dto/response` | Bind path, query and body values, validate DTOs and return explicit response shapes. Recursive comment DTOs form a Composite where roots and replies share the same representation. |
| `Service` | Coordinate transactions, ownership, version checks, thread assembly, mention changes, idempotency and delivery state. |
| `Entity`, `enums` | Map persisted relationships, versions, roles, channels and statuses. |
| `Repository`, `specification` | Encapsulate persistence using the Repository pattern, projections, fetch joins, locks and composable notification predicates. |
| `Security`, `Config` | Authenticate requests and configure keys, access rules, CORS, messaging and scheduling. |
| `Exception`, `util` | Translate failures through `GlobalExceptionalHandler` and share helpers such as mention parsing. |
| `event`, `publisher`, `message` | Spring application events and transactional subscribers implement publish/subscribe. After commit the publisher routes a message carrying the notification ID. |
| `consumer`, `scheduler` | RabbitMQ producers and competing consumers separate submission from delivery. Scheduled work revisits stale queued records and cleans up expired idempotency data. |

## Frontend architecture

[main.tsx](client/src/main.tsx) boots the React application. [App.tsx](client/src/App.tsx) and [routes](client/src/routes) compose providers, lazy page imports, Suspense loading states and route guards.

| Route | Access and behavior |
|---|---|
| `/login` | PublicRoute for signed-out users |
| `/`, `/tasks` | ProtectedRoute leads to the task list, seven tasks per page |
| `/items/:itemType/:itemId`, `/tasks/:itemType/:itemId` | Discussion with optional `?commentId=` focus |
| `/comments/:commentId`, `/profile` | Standalone read-only thread and current user profile |
| `/admin/notifications`, `/admin/templates` | AdminRoute checks the current user. Unauthorized roles reach `/403`. Unknown routes have a fallback page. |

- **Session and requests.** Zustand persists authentication under `comments-mentions-auth` in local storage, synchronizes tabs and schedules expiration using the decoded JWT. A token change replaces the query client. `apiFetch` uses `VITE_API_BASE_URL`, attaches the bearer token, handles empty responses including 202 and 204, and surfaces `ApiError`. A 401 for the active token clears that session.
- **Cache and mutations.** Query keys distinguish item lists, item detail, comment pages, individual threads and notification filters. Creation inserts a temporary comment, reconciles its server ID and refreshes affected discussion and item queries. A logical create attempt carries its own idempotency key. Edit and delete mutations refresh affected data.
- **Threads.** `useInfiniteComments` accumulates five roots per page through **Load more threads**. This is button-driven infinite pagination. Expanding a branch reveals 20 direct replies at a time. **Show more replies** includes the remainder. Linked descendants and new replies can be revealed outside that slice. Deep discussions limit visual indentation. Expanding already fetched replies requires no network call.
- **Mentions.** A 300 ms debounce limits autocomplete traffic. Suggestions use ten results per page and a keyboard-accessible listbox. Resolution batches up to 100 usernames and caches recognized names for highlighting.
- **Admin dashboard.** URL parameters retain filters and pagination. Selecting a card resets the page. Local date boundaries convert to UTC with the day after the selected end date as the exclusive bound. The picker prevents future dates. Statistics ignore status and page so other cards stay meaningful.
- **Live updates.** Queued work triggers five-second polling. Changes in statistics refresh history through the final transition to zero queued, including filtered views. Refresh updates both resources. Only FAILED rows show a retry icon beside the badge. A confirmation modal blocks duplicate submissions while pending. Success invalidates notification queries and reports “Notification queued for retry”.
- **Presentation.** Mantine provides responsive layouts, dark mode, modals, loading indicators and toast notifications. Compact timestamps, full-error tooltips, labeled icon buttons and horizontal scrolling on narrow screens keep history usable.

## Database design

[Schema DDL](server/src/main/resources/db/schema.sql) defines seven tables. Each has an auto-incrementing BIGINT primary key. The diagram shows selected columns. The two comment self-references have different purposes.

```mermaid
erDiagram
    app_user ||--o{ comment : authors
    item ||--o{ comment : contains
    comment o|--o{ comment : parent
    comment o|--o{ comment : root
    app_user ||--o{ mention : receives
    comment ||--o{ mention : includes
    app_user ||--o{ notification : recipient
    comment ||--o{ notification : triggers
    app_user ||..o{ idempotency_record : "logical owner"
    app_user {
        bigint id PK
        varchar username UK
        varchar display_name
        varchar email
        varchar password_hash
        varchar role
    }
    item {
        bigint id PK
        varchar type
        varchar title
    }
    comment {
        bigint id PK
        varchar item_type FK
        bigint item_id FK
        bigint author_id FK
        bigint parent_id FK
        bigint root_id FK
        varchar body
        boolean deleted
        bigint version
        datetime last_activity_at
    }
    mention {
        bigint id PK
        bigint comment_id FK
        bigint user_id FK
    }
    notification {
        bigint id PK
        bigint comment_id FK
        bigint user_id FK
        varchar channel
        varchar status
        int attempts
        text last_error
        datetime created_at
        datetime updated_at
        datetime sent_at
    }
    notification_template {
        bigint id PK
        varchar name UK
        varchar subject
        text body
    }
    idempotency_record {
        bigint id PK
        bigint user_id
        varchar idempotency_key
        varchar request_hash
        int response_status
        json response_body
        timestamp expires_at
    }
```

| Table | Integrity and access paths |
|---|---|
| `app_user` | Unique username. USER and ADMIN roles. The author and recipient foreign keys reference this table. |
| `item` | Unique `(type,id)` supplies the composite target for `comment(item_type,item_id)`. TASK is the supported type. |
| `comment` | A root has no parent. Replies point to the immediate parent and top-level root. `version` supports JPA optimistic locking. Soft deletion masks the body in responses while retaining descendants and the stored row. `idx_comment_item_activity` covers item type, ID, parent and last activity. `idx_comment_root_created` covers root and creation time. |
| `mention` | Unique `(comment_id,user_id)` prevents duplicate references to one recipient in a comment. |
| `notification` | Unique `(comment_id,user_id,channel)` preserves one EMAIL delivery record. Attempts range from 0 to 3. Indexes cover `(user_id,created_at)`, `(status,created_at)`, `created_at` and `(status,updated_at)` for history and recovery. |
| `notification_template` | Unique name. The worker looks up `MENTION_EMAIL` by name. Notifications have no template foreign key or frozen template copy. |
| `idempotency_record` | Unique `(user_id,idempotency_key)` scopes replay to one caller. User ID is a logical reference without a schema FK. A request hash and saved JSON response support replay. `idx_idempotency_expiry` supports cleanup. |

## Security

- Spring Security uses stateless bearer authentication. Form login, HTTP Basic, server logout and CSRF are disabled. The login endpoint and health check are public. Admin operations require ADMIN. Unmatched backend access is denied.
- `DaoAuthenticationProvider` checks BCrypt hashes with cost 12. [Generate-Keys.ps1](server/Generate-Keys.ps1) generates a 3072-bit RSA pair in `server/keys` and refuses to overwrite existing files. Keep the PKCS#8 private key local. The SPKI public key verifies signatures.
- JWT checks include issuer, positive user ID subject, issued-at time, expiration and maximum lifetime with zero clock skew. `AppUserJwtConverter` loads the current database user and role on each authenticated request. The frontend only uses decoded claims to manage its session. Sign in again after expiry.
- Browser logout clears local state. A copied bearer token can remain usable until expiry. Protect local storage from script injection. Keep environment files, PEM files, bearer values and exported Postman secrets out of Git and logs.
- Bean Validation, service checks and database constraints complement each other. Ownership applies to updates and deletes. Template validation limits placeholders and rejects line breaks in subjects. Controller failures use a shared exception handler. Authentication failures can occur earlier in the security filter chain.

## API reference

Paths are relative to `http://localhost:8080`. **Member** means USER or ADMIN. Member and ADMIN requests require `Authorization: Bearer <accessToken>`. Missing or invalid authentication returns 401. Insufficient permissions return 403. **JSON** requires `Content-Type: application/json`. **Key** requires `Idempotency-Key` matching `[a-zA-Z0-9_-]{1,100}`. Other headers are optional for these examples.

| Method | Path | Access | Inputs and purpose | Typical status |
|---|---|---|---|---|
| GET | `/actuator/health` | Public | Service health, details hidden | 200, 503 |
| POST | `/api/auth/login` | Public | JSON `username`, `password` → accessToken, tokenType, expiresIn (seconds) | 200, 400, 401 |
| GET | `/api/users/me` | Member | Current ID, username, display name and role | 200 |
| GET | `/api/users` | Member | Optional `q` (≤100), page, size. Search username or display name | 200, 400 |
| POST | `/api/users/resolve` | Member | JSON `usernames` array of 1–100 nonblank names, each ≤100. Resolve existing names | 200, 400 |
| GET | `/api/items` | Member | page, size. Tasks by ascending ID with live comment counts including replies | 200, 400 |
| GET | `/api/items/{itemType}/{itemId}` | Member | TASK and ID. Fetch one task | 200, 404 |
| GET | `/api/items/{type}/{id}/comments` | Member | TASK, ID, page, size. Page roots with descendants | 200, 400, 404 |
| POST | `/api/items/{type}/{id}/comments` | Member | Key and JSON `body`, optional positive `parentId` on same task | 201, 400, 404, 409 |
| GET | `/api/comments/{id}` | Member | Get entire thread containing the comment | 200, 404 |
| GET | `/api/comments/{commentId}/root-thread` | Member | Required `itemType` and `itemId`. Check membership and load root tree | 200, 400, 404 |
| PUT | `/api/comments/{id}` | Owner | JSON `body` and current nonnegative `version` | 200, 400, 403, 404, 409 |
| DELETE | `/api/comments/{id}` | Owner | Soft-delete, empty response | 204, 403, 404 |
| GET | `/api/notifications` | ADMIN | Optional `userId`, `status`, `from`, `to`, page, size. Newest first | 200, 400 |
| GET | `/api/notifications/statistics` | ADMIN | Optional `userId`, `from`, `to`. Aggregate all matching rows | 200, 400 |
| POST | `/api/notifications/{notificationId}/retry` | ADMIN | Failed notification ID, empty request and success response | 202, 404, 409, 422 |
| GET | `/api/notification-templates/{id}` | ADMIN | Template by numeric ID | 200, 404 |
| PUT | `/api/notification-templates/{id}` | ADMIN | JSON `subject` and `body` | 200, 400, 404 |
| GET | `/api/notification-templates/by-name/{name}` | ADMIN | Template by name, e.g. `MENTION_EMAIL` | 200, 404 |
| PUT | `/api/notification-templates/by-name/{name}` | ADMIN | JSON `subject` and `body` | 200, 400, 404 |

**Pagination and filters.** Paged APIs default to `page=0&size=20` and accept sizes 1–100. Responses contain `content`, `page`, `size`, `totalElements`, `totalPages` and `hasNext`. History uses a positive recipient `userId`, QUEUED/SENT/FAILED status and UTC creation instants in `[from,to)`. Supply either bound or both with `from < to`.

```http
GET /api/notifications?userId=1&status=FAILED&from=2026-01-01T00:00:00Z&to=2027-01-01T00:00:00Z&page=0&size=5
```

**Create a comment.** For `POST /api/items/TASK/1/comments` supply a fresh key per logical submission and retain it for network retries. Comments require 1–5000 characters with nonblank content.

```json
{"body":"Can you check this, @ananth?"}
```

Illustrative 201 response with sample IDs

```json
{"id":42,"parentId":null,"mentions":[{"id":1,"username":"ananth","displayName":"Ananth"}]}
```

For a reply include `"parentId":42` in the create body. To edit, read the comment version first and send e.g. `{"body":"Updated request","version":0}` to `PUT /api/comments/42`. A stale version returns 409. Deleted comments display `[deleted]`.

**Template input.** Both fields are required. The subject allows up to 255 characters and the body up to 10,000. Use supported placeholders only.

```json
{"subject":"{{author}} mentioned you on {{itemTitle}}","body":"{{snippet}}\n\n{{link}}"}
```

**Statistics.** A grouped count by status fills missing enum values with zero. Both percentages use the total including queued rows, rounded half-up to two decimals. An empty result returns zeros. Example for the untouched bulk seed

```json
{
  "totalCount": 120000,
  "statusCounts": {"QUEUED": 0, "SENT": 108000, "FAILED": 12000},
  "sentPercentage": 90.00,
  "failedPercentage": 10.00
}
```

**Errors.** Handler responses carry `status` and `message`. Validation can include `errors` entries with `field` and `message`. Example for a create request missing its key

```json
{"status":400,"message":"Missing required header: Idempotency-Key"}
```

## Local development

Use PowerShell 7.4 or newer for the commands below. Start each new terminal at the repository root. Install Git, JDK 21 with `JAVA_HOME` configured, Node.js 22 with npm and Docker Desktop running Linux containers. Maven downloads through the wrapper. The example hash generator uses Python 3 with the Windows `py` launcher and bcrypt. An existing local BCrypt tool also works.

### 1. Clone and configure

```powershell
git clone https://github.com/ananthdevop-16/Comments-And-Mentions.git comments-mentions
Set-Location comments-mentions
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
notepad.exe .env
```

Use [.env.example](.env.example) as a list of settings. Compose reads the root `.env`. Spring imports `../.env` as Java properties when started from `server`. Use one plain `NAME=value` per line without trailing comments or surrounding quotes. Set the database name exactly as below because both SQL scripts select it explicitly.

| Settings | Local configuration |
|---|---|
| `MYSQL_DATABASE`, `MYSQL_PORT` | `comments_mentions`, `3307` |
| `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD` | Choose a non-root app user and separate strong local passwords before first startup. |
| `RABBITMQ_DEFAULT_USER`, `RABBITMQ_DEFAULT_PASS` | Choose a local broker account and password. Keep the default virtual host `/`. |
| `RABBITMQ_PORT`, `RABBITMQ_MANAGEMENT_PORT` | `5672`, `15672`. The backend connects to loopback port 5672. |
| `MAILPIT_SMTP_PORT`, `MAILPIT_UI_PORT` | `1025`, `8025`. Spring defaults to `MAIL_HOST=localhost` and `MAIL_PORT=1025` without SMTP authentication. |
| `JWT_ISSUER`, `JWT_EXPIRATION_SECONDS` | Example local issuer `comments-mentions` and lifetime `900` seconds |
| `JWT_PRIVATE_KEY`, `JWT_PUBLIC_KEY` | `file:./keys/private.pem` and `file:./keys/public.pem` respectively |
| `APP_FRONTEND_URL`, `CORS_ALLOWED_ORIGIN` | Both default to `http://localhost:5173`. The first builds email links. |

### 2. Generate keys and start infrastructure

```powershell
.\server\Generate-Keys.ps1
docker compose version
docker compose up -d --wait
docker compose ps
```

Skip key generation when the pair already exists. [Development Compose](docker-compose.yml) starts MySQL, RabbitMQ with management and Mailpit. Spring declares the queues, exchanges and bindings on connection. Keep SMTP pointed at Mailpit during development.

### 3. Initialize a fresh development database

**Run once on an empty development database.** Hibernate validates the schema and SQL initialization is disabled. Load [schema.sql](server/src/main/resources/db/schema.sql) before [seed.sql](server/src/main/resources/db/seed.sql). Keep this terminal open through both blocks.

```powershell
function Invoke-DevelopmentSql([string]$Sql) {
    $Sql | docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u"$MYSQL_USER" "$MYSQL_DATABASE"'
    if ($LASTEXITCODE -ne 0) { throw 'MySQL import failed' }
}
Invoke-DevelopmentSql (Get-Content -Raw .\server\src\main\resources\db\schema.sql)
```

The sample seed creates five accounts, five tasks and the mention template. Accounts without a supplied hash cannot log in. The following example prompts for separate demo passwords for `admin` and `ananth`, then passes both hashes and the seed through **one MySQL session**. Use nonempty passwords of at most 72 UTF-8 bytes.

```powershell
py -m pip install --user bcrypt
function New-DemoHash {
    $hash = py -c "import bcrypt,getpass; p=getpass.getpass('New demo password: ').encode(); assert 0<len(p)<=72; print(bcrypt.hashpw(p,bcrypt.gensalt(rounds=12)).decode())"
    if ($LASTEXITCODE -ne 0 -or $hash.Length -ne 60) { throw 'Hash generation failed' }
    return $hash
}
Write-Host 'Choose the admin password'
$adminHash = New-DemoHash
Write-Host 'Choose the ananth password'
$userHash = New-DemoHash
$seed = Get-Content -Raw .\server\src\main\resources\db\seed.sql
Invoke-DevelopmentSql "SET @seed_admin_hash='$adminHash', @seed_ananth_hash='$userHash';`n$seed"
Remove-Variable adminHash,userHash,seed
```

Other optional seed variables are `@seed_ravi_hash`, `@seed_meena_hash` and `@seed_kumar_hash`. Generate independent hashes before seeding. There is no registration endpoint.

### 4. Run the API

```powershell
Set-Location server
.\mvnw.cmd spring-boot:run
```

The first invocation resolves Maven and project dependencies. On Linux or macOS use `./mvnw`. Wait for the application to start.

### 5. Run the browser app

In a second terminal run

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
Set-Location client
npm ci
$env:VITE_API_BASE_URL = '/api'
npm run dev -- --port 5173 --strictPort
```

[Vite](client/vite.config.ts) proxies `/api` to port 8080. Use this same-origin path for comment creation. The direct cross-origin header allowlist omits `Idempotency-Key`.

| Local service | Address |
|---|---|
| Browser | [localhost:5173](http://localhost:5173) |
| REST base and health | `http://localhost:8080/api` · [Actuator health](http://localhost:8080/actuator/health) |
| MySQL | `127.0.0.1:3307` |
| RabbitMQ | `127.0.0.1:5672` · [Management](http://localhost:15672) |
| Mailpit | `localhost:1025` SMTP · [Inbox](http://localhost:8025) |

Stop the application terminals with Ctrl+C. From the repository root, `docker compose down` retains named volumes. Changing first-run credentials in `.env` does not update users in existing volumes.

### Demo

1. Sign in as `admin`, open a task and write a comment mentioning `@ananth`. Reply to the comment.
2. Open Mailpit, inspect the rendered text and follow the link in a signed-in browser. Check that the correct comment is revealed.
3. Visit [notification history](http://localhost:5173/admin/notifications), compare the cards with the rows, select a status and refresh the page to check URL persistence.
4. For a controlled local failure, stop only Mailpit with `docker compose stop mailpit`. Create a **new** mention on a new comment and wait for three failed SMTP attempts. Health can report DOWN while SMTP is unavailable.
5. Run `docker compose start mailpit`, confirm retry on the FAILED row and watch the status and inbox. A fast send can finish before the next poll. Use the development stack for this exercise.

## Testing

### Manual API checks

No exported Postman collection was found. Create a local environment with `baseUrl=http://localhost:8080`. Use a private local secret for the password. Send `POST {{baseUrl}}/api/auth/login` with JSON `{"username":"{{username}}","password":"{{password}}"}`. Use the returned `accessToken` as a private Bearer value for protected requests. Keep the token out of synced collections.

| Try | Expected observation |
|---|---|
| Read `/api/users/me` with and without authentication | Profile, then 401 |
| Read statistics with USER and ADMIN tokens | 403, then 200 |
| Create with a key, repeat exactly, then change the body under that key | Same 201 ID twice, then 409. Omitting the key gives 400. |
| Edit with a stale version or another user's token | 409 or 403 respectively |
| Filter history with reversed date bounds or `userId=0` | 400 |
| Retry an eligible failure, a SENT row, a missing ID and a failure whose mention was removed | 202, 409, 404 and 422 respectively |

### Backend verification

From the root, start Docker for integration tests. Run the following from the same terminal. `clean verify` includes unit tests, so the first test command is optional.

```powershell
Set-Location server
.\mvnw.cmd test
.\mvnw.cmd clean verify
.\mvnw.cmd test-compile org.pitest:pitest-maven:mutationCoverage
```

| Check | Purpose and implementation | Output under `server/target` |
|---|---|---|
| Surefire | JUnit and Mockito `*Test` suites cover service decisions, utilities, security, publishing, listeners and worker behavior. | `surefire-reports/` |
| Failsafe | Spring Boot Test and MockMvc `*IT` suites exercise real persistence, validation, permissions, statistics, concurrent retry and transaction boundaries. | `failsafe-reports/` |
| Testcontainers and GreenMail | Temporary MySQL and RabbitMQ instances use dynamically supplied connection settings. The delivery pipeline checks RabbitMQ to SMTP using GreenMail and asynchronous assertions. Mailpit serves manual and browser tests. | Integration test reports and console logs |
| JaCoCo | Merge unit and integration execution data, report and check bundle line coverage **≥80%** during verify. | `site/jacoco/index.html` and `site/jacoco/jacoco.csv` |
| PIT | Mutate `com.comments.server.Service.*` against `com.comments.server.Service.*Test`. Enforced mutation score **≥65%**. | `pit-reports/index.html` and `pit-reports/mutations.xml` |

The [POM](server/pom.xml) is authoritative where [TESTING.md](TESTING.md) differs. Existing local reports inspected on 2027-01-02 showed **1,243 of 1,402 lines covered (88.66%)** and **172 of 232 mutations detected (74.14%)**. These are separate report snapshots generated at different times. Regenerate both to evaluate a particular revision. `clean` removes previous target reports.

### Frontend checks

```powershell
Set-Location client
npm ci
$env:VITE_API_BASE_URL = '/api'
npx tsc -b
npm run lint
npm run build
```

TypeScript checks the project references, ESLint reports source issues and Vite writes production assets to `client/dist`. Diagnostics appear in the terminal.

### Browser tests

Stop the local backend first because the E2E profile also uses 8080. The [E2E stack](docker-compose.e2e.yml) uses MySQL 3308, RabbitMQ 5673 with management 15673, and Mailpit SMTP 1026 with inbox 8026. The browser server runs on 5174. Use an isolated test database. The E2E profile creates schema and fixture data through Hibernate and `E2eDataSeeder`. Some dashboard tests also prepare database fixtures using Docker.

On Windows install OpenSSL on PATH and run

```powershell
docker compose -f docker-compose.e2e.yml up -d --wait
Push-Location client
npm ci
npx playwright install chromium
Pop-Location
$env:VITE_API_BASE_URL = '/api'
.\e2e-run.ps1
docker compose -f docker-compose.e2e.yml down
```

[PowerShell runner](e2e-run.ps1) prepares temporary keys and launches the backend and Vite for three Playwright runs. [Bash runner](e2e-run.sh) is the CI path. On Linux with OpenSSL, curl, setsid, Docker, JDK 21 and Node 22, use

```bash
(cd client && npm ci && npx playwright install --with-deps chromium)
chmod +x server/mvnw
bash e2e-run.sh
```

The Bash script manages Compose and removes E2E volumes during cleanup. Playwright uses one Chromium worker with zero retries. Inspect `client/playwright-report` or numbered `playwright-report-run*` directories and `client/test-results` for retained failure traces, screenshots and videos.

| [Browser suite](client/e2e) | Scope |
|---|---|
| `smoke.spec.ts` | Login, protected navigation and logout |
| `notification-flow.spec.ts` | Real template edit, task mention, history and Mailpit check |
| `history-filters.spec.ts` | Status filtering, clear and empty states |
| `notification-dashboard.spec.ts` | Real role guards, API totals, pagination, recipient/date filters, confirmation, cancel, ineligible and successful retry through Mailpit. Intercepted API responses exercise final polling transitions and retry errors deterministically. |
| `incremental-replies.spec.ts` | Mocked API trees verify ordered batches, independent reply controls and linked paths beyond initial slices. Use the bulk environment for actual large responses. |

## Bulk dataset

The [bulk Compose project](docker-compose.bulk.yml) owns a separate MySQL volume on `127.0.0.1:3310`. On first initialization it loads the schema and [seed-large.sql](server/src/main/resources/db/seed-large.sql). No broker, SMTP server or running API is needed to seed. **Never run the large seed against the development database.**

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

Generated accounts start with password login disabled. In the terminal with `New-DemoHash` defined above, generate a distinct hash and update only `bulk1` in the isolated database. Despite its name, the provisioned database account can update this schema.

```powershell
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

See [k6 instructions](performance-tests/README.md), [runner](performance-tests/run.js) and [request factories](performance-tests/workloads.js). Use the verified bulk seed and an admin account. Setup accepts `JWT` or logs in once using `ADMIN_USERNAME` and `ADMIN_PASSWORD`, then checks the current user. Business requests are GETs. Choose a token lifetime longer than the run.

```powershell
$env:BASE_URL = 'http://127.0.0.1:18081'
$env:ADMIN_USERNAME = 'bulk1'
$env:ADMIN_PASSWORD = Read-Host 'Bulk admin password' -MaskInput
k6 run --no-usage-report -e WORKLOAD=smoke .\performance-tests\run.js
```

Run the following individually on an isolated environment. Establish a baseline first. For the mixed test change `VUS=1` to 10, 25, 50 and 100 in separate runs, examining errors and saturation before each increase.

```powershell
k6 run --no-usage-report -e WORKLOAD=mixed -e VUS=1 -e DURATION=2m .\performance-tests\run.js
k6 run --no-usage-report -e WORKLOAD=wide -e VUS=1 -e DURATION=1m .\performance-tests\run.js
k6 run --no-usage-report -e WORKLOAD=deep -e VUS=1 -e DURATION=1m .\performance-tests\run.js
Remove-Item Env:JWT, Env:ADMIN_USERNAME, Env:ADMIN_PASSWORD -ErrorAction SilentlyContinue
```

| Scenario | Requests | Initial latency threshold |
|---|---|---|
| smoke | One VU, one read per operation including both heavy threads | Maximum <20 s per operation |
| mixed | Shuffled 20-request cycles per VU. 20% items, 30% ordinary task comments, 15% mention search, 15% history, 10% history by recipient and status, 10% statistics | p95 <500 ms per operation |
| wide | Full thread for comment 1 | p95 <2,500 ms |
| deep | Root lookup for comment 40500 on task 2, checking the chain | p95 <1,500 ms |

Each endpoint must receive traffic and have an error rate below 1%. The wider budgets account for larger serialized trees. These are starting thresholds for investigation. They are neither measured performance nor project service guarantees. A randomized 0.5–2 second pause models reading time. The terminal summary includes endpoint-tagged `business_latency` (average, median, p95, maximum), `business_requests` (count and throughput) and `business_errors` (status or response-check failures). Smoke samples are too sparse for capacity conclusions.

## Performance decisions

| Implementation | Benefit | Cost or limit |
|---|---|---|
| Indexed activity, root and notification queries | Match frequent filters and ordering, including stale queued scans | Extra storage and write maintenance |
| Grouped task counts, author fetch joins and notification entity graphs | Avoid a separate count or lazy association query for every row | More data per joined query |
| Offset pages and incremental root loading | Keep navigation simple and bound roots per request | Deep offsets cost more. Sorting by activity can move rows while browsing. |
| Dedicated item retrieval and indexed `root_id` lookup | Open a link without scanning task or comment pages | A single root may still have thousands of descendants |
| Batch descendant fetch and in-memory tree assembly | Avoid an SQL query per nesting level | Response size and heap use scale with the full selected trees |
| Incremental reply rendering | Limit mounted DOM nodes and interaction work | The browser still downloads and parses all descendants |
| Debounced mention search and batch resolution | Reduce requests per keystroke and per rendered handle | Short delay and cached names can become stale |
| Grouped statistics and React Query caching | Count all matching rows in one query and reuse results | Polls add reads while work is queued |
| Optimistic UI and server idempotency | Immediate feedback and safe retries for the same submission | Temporary state needs reconciliation. Replay storage requires cleanup. |
| Asynchronous mail and scheduled recovery | Keep SMTP latency outside comment requests and repair missed publication | Eventual consistency, possible duplicate sends and worker locks held during SMTP |

## Continuous integration

[ci.yml](.github/workflows/ci.yml) runs on pushes to `main` and `feat/ci-cd` and pull requests into `main`.

| Job | Validation |
|---|---|
| Backend | Check Docker, set up Temurin 21, run Maven clean verify including the JaCoCo check, then PIT with the service mutation gate |
| Frontend | Set up Node 22, install locked dependencies, type-check, lint and build |
| Browser | Wait for backend and frontend, install Chromium with system dependencies, run `bash e2e-run.sh` and collect browser artifacts |

The workflow uses GitHub Actions including `checkout@v6`, `setup-java@v4`, `setup-node@v4` and `upload-artifact@v4`. Report retention is configured for 14 days.

[validation.yml](.github/workflows/validation.yml) covers pushes to all branches and pull requests targeting `main` on open, synchronize, reopen and edit. It checks PR titles and non-merge commit subjects against a Conventional Commit pattern such as `feat(comments): add nested replies`. Supported types are `feat`, `fix`, `docs`, `style`, `refactor`, `perf`, `test`, `build`, `ci`, `chore` and `revert`. Scope and breaking-change `!` are optional. Range checks depend on the base and head commits being available in the checkout.

These files describe validation jobs. Repository branch protection settings and deployment status cannot be inferred from them.

## Repository structure

```text
.
├── .github/workflows/
│   ├── ci.yml
│   └── validation.yml
├── .env.example
├── docker-compose.yml                 Development infrastructure
├── docker-compose.e2e.yml             Browser test services
├── docker-compose.bulk.yml            Isolated large MySQL dataset
├── e2e-run.ps1
├── e2e-run.sh
├── TESTING.md
├── server/
│   ├── pom.xml
│   ├── mvnw, mvnw.cmd, .mvn/          Maven wrapper
│   ├── Generate-Keys.ps1
│   ├── Generate-Token.ps1             Local token helper
│   └── src/
│       ├── main/java/com/comments/server/
│       │   ├── ServerApplication.java
│       │   ├── Controller/, Service/, Repository/, Entity/
│       │   ├── dto/, enums/, specification/, util/
│       │   ├── Config/, Security/, Exception/
│       │   └── event/, message/, publisher/, consumer/, scheduler/
│       ├── main/resources/
│       │   ├── application.properties
│       │   ├── application-bulk.properties
│       │   ├── application-e2e.properties
│       │   └── db/
│       │       ├── schema.sql
│       │       ├── seed.sql
│       │       ├── seed-large.sql
│       │       └── verify-large.sql
│       ├── test/java/com/comments/server/   Unit and integration tests
│       └── test/resources/application-test.properties
├── client/
│   ├── package.json, package-lock.json
│   ├── vite.config.ts, playwright.config.ts
│   ├── e2e/                           Chromium specifications
│   └── src/
│       ├── main.tsx, App.tsx
│       ├── api/, routes/, hooks/, components/, pages/, theme/, utils/
│       └── features/
│           ├── auth/, items/, comments/, mentions/
│           └── notifications/, templates/
└── performance-tests/
    ├── README.md
    ├── run.js                         k6 setup, scenarios and metrics
    └── workloads.js                   Request mix and data assertions
```

## Troubleshooting

| Symptom | Check and action |
|---|---|
| Docker fails to start services | Run `docker info`, `docker compose ps` and `docker compose logs --tail 80`. Check Linux containers, free ports and populated environment values. Add the appropriate `-f` for isolated stacks. Redact logs before sharing. |
| MySQL connection or schema error | Match 3307 development, 3308 E2E or 3310 bulk. Verify the active profile and initialized volume credentials. For a fresh development volume load schema before seed. Avoid reseeding an existing database. |
| RabbitMQ connection refused or login rejected | Inspect `docker compose logs rabbitmq` and the management UI. Verify port 5672, virtual host and credentials. Bulk deliberately disables delivery. |
| JWT configuration failure | Start Maven from `server`, verify both key paths and issuer settings and check system time. Do not regenerate a working pair to fix an expired token. |
| 401 or 403 | For 401 sign in again and check the Bearer header, profile and account. For 403 check `/api/users/me` and ownership. ADMIN cannot edit another author's comment. |
| Comment submission blocked | Use the Vite proxy and verify the key header. A missing key gives 400. A 409 on creation means the same key was used with a different request. Use a fresh key for a new intent. |
| Edit returns 409 | Reload the thread, compare the latest body, merge changes and submit the current version. |
| Mail stays queued or fails | Inspect attempts, last error, Mailpit, broker queue depth and worker logs. Allow the retry and recovery delays. Check the comment, recipient, mention and template before retrying. A 422 requires resolving eligibility. |
| Testcontainers cannot connect | Run `docker info` in the Maven shell, verify Docker access and image pulls and check `server/target/failsafe-reports`. Testcontainers uses dynamically mapped ports. |
| Frontend compile or build fails | Check `node --version` against CI, run `npm ci` from `client` and isolate diagnostics with `npx tsc -b` and `npm run lint`. Restart Vite after changing environment settings. |
| Browser tests reach the wrong server | Free 8080 and 5174, check E2E Compose and `VITE_API_BASE_URL=/api`, then inspect the retained Playwright trace. |
