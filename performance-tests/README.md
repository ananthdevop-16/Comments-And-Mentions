# Comments & Mentions performance tests

Run from the repository root in Windows PowerShell with k6 v2.4.0. No npm
install, database connection or k6 extension is required. These scripts measure
HTTP responses. They do not measure browser rendering or interactions.

## Prerequisites

1. Start the [bulk environment](../README.md#load-the-large-test-dataset) with
   the seeded MySQL database on port 3310 and the **bulk** backend on port 18081.
   The scripts assume 500 tasks, 100 users, 110,000 comments and 120,000
   notifications with the repository's seed IDs. No direct SQL is executed.
2. Use a bulk ADMIN session valid for the whole run. The role is required for
   notification history and statistics. Only use a system you control.
3. Set the executable and server origin. Do not include `/api` in `BASE_URL`.

```powershell
$k6 = 'C:\Program Files\k6\k6.exe'
& $k6 version
$env:BASE_URL = 'http://127.0.0.1:18081'
Invoke-RestMethod "$env:BASE_URL/actuator/health"
```

Choose one authentication method. For a raw access token without the
`Bearer` prefix, use a temporary local file outside the repository.

```powershell
$env:JWT = (Get-Content -Raw -LiteralPath (Read-Host 'JWT file path')).Trim()
```

Alternatively, prompt for credentials once. Do not put a password or JWT on
the command line, in source control, or in a shared report.

```powershell
Remove-Item Env:JWT -ErrorAction SilentlyContinue
$credential = Get-Credential -Message 'Bulk ADMIN login'
$env:ADMIN_USERNAME = $credential.UserName
$env:ADMIN_PASSWORD = $credential.GetNetworkCredential().Password
```

`setup()` uses `JWT` if present. Otherwise it sends one JSON
`POST /api/auth/login` with username and password and reads `accessToken`.
Both paths call `GET /api/users/me` once to verify ADMIN before sharing the
session across VUs. Redirects are disabled. No business writes, manual retries
or email operations are performed. Avoid HTTP debug logging and use HTTPS for
non-loopback deployments.

## Start small

```powershell
& $k6 run --no-usage-report -e WORKLOAD=smoke .\performance-tests\run.js
```

Smoke is the default. It runs one VU, one request per operation (eight total),
and ignores `VUS` and `DURATION`. Check for 16 passing checks and zero
`business_errors` before proceeding. One sample per endpoint is insufficient
for latency conclusions.

## Mixed workload

The following are independent manual runs. Review errors, CPU, memory, GC,
database load and response times before increasing concurrency. Keep the
dataset and duration consistent when comparing runs.

```powershell
& $k6 run --no-usage-report -e WORKLOAD=mixed -e VUS=1   -e DURATION=2m .\performance-tests\run.js
& $k6 run --no-usage-report -e WORKLOAD=mixed -e VUS=10  -e DURATION=2m .\performance-tests\run.js
& $k6 run --no-usage-report -e WORKLOAD=mixed -e VUS=25  -e DURATION=2m .\performance-tests\run.js
& $k6 run --no-usage-report -e WORKLOAD=mixed -e VUS=50  -e DURATION=2m .\performance-tests\run.js
& $k6 run --no-usage-report -e WORKLOAD=mixed -e VUS=100 -e DURATION=2m .\performance-tests\run.js
```

Each VU shuffles 20 reads per cycle. Partial cycles can vary from the target
shares. The closed workload sleeps a random 0.5–2 seconds after each read.
Slow responses reduce throughput. Defaults for timed runs are one VU and
one minute. Pages are zero-based, with a 60% preference for page zero on
paginated browsing operations.

| Endpoint tag | Share | GET path and parameters |
|---|---:|---|
| items | 20% | `/api/items?page=0..24&size=20` |
| comments | 30% | `/api/items/TASK/{12..500}/comments?page=0..11&size=5` |
| mentions | 15% | `/api/users?q=bulk{1..9}&page=0&size=10` |
| history | 15% | `/api/notifications?page=0..49&size=20` |
| filtered | 10% | `/api/notifications?status={FAILED|SENT}&userId={1..100}&page=0..2&size=20` |
| statistics | 10% | `/api/notifications/statistics` |

Filtered reads use 70% FAILED and 30% SENT to emphasize troubleshooting.
The bulk seed has no queued rows. The normal comment workload excludes
tasks 1–11 to keep the exceptional threads out of routine measurements.

## Separate heavy-thread scenarios

```powershell
& $k6 run --no-usage-report -e WORKLOAD=wide -e VUS=1 -e DURATION=1m .\performance-tests\run.js
& $k6 run --no-usage-report -e WORKLOAD=deep -e VUS=1 -e DURATION=1m .\performance-tests\run.js
```

- **wide** calls `GET /api/comments/1` and checks at least 10,000 direct replies belonging to root 1.
- **deep** calls `GET /api/comments/40500/root-thread?itemType=TASK&itemId=2`
  and walks the 500 parent-child links from root 2 to comment 40500.

Both scenarios parse the complete response to catch truncated JSON even on
HTTP 200. Large payloads can consume significant load-generator memory and
bandwidth. Monitor k6 itself before increasing VUs.

## Metrics and starting thresholds

These are proposed local testing budgets. The project specification does
not mandate them. Adjust them after collecting repeated baselines.

| Metric | Initial gate | Interpretation |
|---|---|---|
| `business_latency` | Mixed p95 < 500 ms per endpoint | Interactive list, search and aggregate reads |
| `business_latency` | Wide p95 < 2,500 ms, deep p95 < 1,500 ms | More time for serialization and transfer, especially for the wide response |
| `business_errors` | < 1% per endpoint | HTTP failures and invalid payloads both count |
| `business_requests` | At least one sample for each selected operation | Detect missing coverage on short runs |

Smoke uses a 20-second maximum per request instead of p95. Its single
sample means one error fails the run. A failed threshold returns a nonzero
exit code. Use `$LASTEXITCODE` to check the result.

Read the `avg` and `p(95)` columns of the time trend, the counter's requests
per second and the error-rate percentage. The `endpoint` tag identifies each
operation. Latency uses k6 HTTP duration (send, wait and receive), excluding
connection setup, client JSON validation and think time. Business metrics
exclude authentication requests. Built-in HTTP metrics include setup traffic.
Use longer runs for meaningful per-endpoint percentiles at one VU.

Clear session credentials after testing and remove any temporary JWT file.

```powershell
Remove-Item Env:JWT, Env:ADMIN_USERNAME, Env:ADMIN_PASSWORD -ErrorAction SilentlyContinue
Remove-Variable credential -ErrorAction SilentlyContinue
```
