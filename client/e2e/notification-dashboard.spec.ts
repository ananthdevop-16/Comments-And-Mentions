import { execFileSync } from "node:child_process";
import { randomUUID } from "node:crypto";
import { expect, test, type Page } from "@playwright/test";

interface StatisticsPayload {
  totalCount: number;
  statusCounts: Record<"SENT" | "QUEUED" | "FAILED", number>;
  sentPercentage: number;
  failedPercentage: number;
}

async function login(page: Page, admin = true) {
  await page.goto("/login");
  await page.getByLabel(/username/i).fill(admin ? process.env.E2E_ADMIN_USERNAME || "admin" : "bob");
  await page.getByRole("textbox", { name: "Password" })
    .fill(admin ? process.env.E2E_ADMIN_PASSWORD || "Admin123!" : "User123!");
  await page.getByRole("button", { name: /sign in|log in|login/i }).click();
  await expect(page).not.toHaveURL(/\/login/);
}

// Only seed the isolated compose database. The HTTP, worker, broker and SMTP paths are real.
function seedHistory() {
  const tag = randomUUID();
  const sql = `
    START TRANSACTION;
    SET @author = (SELECT id FROM app_user WHERE username='admin');
    SET @bob = (SELECT id FROM app_user WHERE username='bob');
    SET @item = (SELECT id FROM item WHERE title='E2E Task Alpha' LIMIT 1);
    INSERT INTO comment (item_type,item_id,author_id,body,created_at,deleted,last_activity_at,version)
      SELECT 'TASK',@item,@author,CONCAT('QA ${tag} @bob ',n),UTC_TIMESTAMP(6),0,UTC_TIMESTAMP(6),0
      FROM (SELECT 1 n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6) rows_to_seed;
    INSERT INTO mention (comment_id,user_id)
      SELECT id,@bob FROM comment WHERE body LIKE 'QA ${tag} %' AND body NOT LIKE '% 5';
    INSERT INTO notification (comment_id,user_id,channel,status,attempts,last_error,created_at,updated_at,sent_at)
      SELECT id,@bob,'EMAIL',IF(RIGHT(body,1)>4,'FAILED','SENT'),IF(RIGHT(body,1)>4,3,0),
        IF(RIGHT(body,1)>4,'SMTP failure',NULL),UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),
        IF(RIGHT(body,1)>4,NULL,UTC_TIMESTAMP(6))
      FROM comment WHERE body LIKE 'QA ${tag} %' ORDER BY body;
    COMMIT;
    SELECT n.id FROM notification n JOIN comment c ON c.id=n.comment_id
      WHERE c.body LIKE 'QA ${tag} %' ORDER BY c.body DESC LIMIT 2;
  `;
  const ids = execFileSync("docker", ["exec", "-i", process.env.E2E_MYSQL_CONTAINER || "comments-mysql-e2e",
    "sh", "-c", 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N -B -ue2e_user comments_mentions_e2e'],
  { input: sql, encoding: "utf8" }).trim().split(/\s+/);
  expect(ids).toHaveLength(2);
  return { eligible: ids[0], removed: ids[1], tag };
}

const path = "/admin/notifications";
const statsPath = "/api/notifications/statistics";
const card = (page: Page, name: string) => page.getByRole("region", { name: "Notification statistics" })
  .getByRole("button", { name: new RegExp("^" + name) });

test("real: normal user is redirected before admin notification data loads", async ({ page }) => {
  await login(page, false);
  const requests: string[] = [];
  page.on("request", req => {
    if (req.url().includes("/api/notifications")) requests.push(req.url());
  });
  await page.goto(path + "?status=FAILED");
  await expect(page).toHaveURL(/\/403$/);
  expect(requests).toEqual([]);
});

test("real: cards match API, pagination and applied recipient/date filters survive card navigation", async ({ page }) => {
  seedHistory();
  await login(page);
  const stats = page.waitForResponse(r => new URL(r.url()).pathname === statsPath);
  await page.goto(path);
  const data: StatisticsPayload = await (await stats).json();
  await expect(card(page, "Total").locator("strong")).toHaveText(data.totalCount.toLocaleString());
  for (const key of ["SENT", "QUEUED", "FAILED"] as const) {
    const metric = card(page, key[0] + key.slice(1).toLowerCase());
    await expect(metric.locator("strong")).toHaveText(data.statusCounts[key].toLocaleString());
    const percent = key === "SENT" ? data.sentPercentage : key === "FAILED" ? data.failedPercentage
      : 100 * data.statusCounts.QUEUED / data.totalCount;
    await expect(metric).toContainText(percent.toLocaleString(undefined, { maximumFractionDigits: 2 }) + "%");
  }
  await page.getByRole("combobox", { name: "Recipient" }).fill("bob");
  await page.getByRole("option", { name: /Bob User/ }).click();
  await page.getByLabel("From", { exact: true }).fill("2020-01-01");
  const today = await page.evaluate(() => new Date().toLocaleDateString("sv-SE"));
  await page.getByLabel("To", { exact: true }).fill(today);
  const filtered = page.waitForResponse(r => new URL(r.url()).pathname === statsPath);
  await page.getByRole("button", { name: "Apply filters" }).click();
  const scope = new URL((await filtered).url()).searchParams;
  expect([...scope.keys()].sort()).toEqual(["from", "to", "userId"]);
  expect(scope.get("userId")).toMatch(/^\d+$/);
  const second = page.waitForResponse(r => new URL(r.url()).searchParams.get("page") === "1");
  await page.getByRole("button", { name: "Page 2", exact: true }).click();
  const secondPage = await (await second).json();
  await expect(page.locator("tbody tr").first().locator("td").first()).toHaveText("#" + secondPage.content[0].id);
  await card(page, "Failed").click();
  await expect(page).toHaveURL(/status=FAILED/);
  const params = new URL(page.url()).searchParams;
  expect(params.has("page")).toBe(false);
  expect(params.get("userId")).toBe(scope.get("userId"));
  expect(params.get("from")).toBe("2020-01-01");
  expect(params.get("to")).toBe(today);
  expect(params.get("size")).toBe("5");
  await expect(page.locator("tbody").getByText("FAILED").first()).toBeVisible();
  await expect(page.locator("tbody").getByText("SENT")).toHaveCount(0);
  await page.reload();
  await expect(card(page, "Failed")).toHaveAttribute("aria-pressed", "true");
  await card(page, "Total").click();
  await expect(page).not.toHaveURL(/status=/);
  await expect(page.locator("tbody").getByText("SENT").first()).toBeVisible();
});

test("real: cancel, ineligible retry and accepted retry through RabbitMQ to Mailpit", async ({ page, request }) => {
  test.setTimeout(60000);
  const { eligible, removed, tag } = seedHistory();
  await login(page);
  await page.goto(path);
  const open = (id: string) => page.getByRole("button", { name: "Retry notification #" + id, exact: true }).click();
  const dialog = page.getByRole("dialog");
  const confirm = dialog.getByRole("button", { name: "Confirm retry" });
  const posts: string[] = [];
  page.on("request", req => {
    if (req.url().endsWith("/retry")) posts.push(new URL(req.url()).pathname);
  });
  await open(eligible);
  await dialog.getByRole("button", { name: "Cancel", exact: true }).click();
  await expect(dialog).toBeHidden();
  expect(posts).toEqual([]);
  await open(removed);
  const rejected = page.waitForResponse(r => r.url().endsWith("/" + removed + "/retry"));
  await confirm.click();
  expect((await rejected).status()).toBe(422);
  await expect(page.getByText(/Mention removed before delivery/)).toBeVisible();
  const failed = card(page, "Failed").locator("strong");
  const before = Number(await failed.innerText());
  await open(eligible);
  const accepted = page.waitForResponse(r => r.url().endsWith("/" + eligible + "/retry"));
  await confirm.click();
  const response = await accepted;
  expect(response.status()).toBe(202);
  expect(response.request().method()).toBe("POST");
  expect(response.request().postData()).toBeNull();
  expect(await response.text()).toBe("");
  await expect(page.getByText("Notification queued for retry")).toBeVisible();
  await expect(failed).toHaveText(String(before - 1));
  const row = page.locator("tbody tr").filter({ has: page.getByRole("cell", { name: "#" + eligible, exact: true }) });
  await expect(row.getByText("SENT", { exact: true })).toBeVisible({ timeout: 20000 });
  await expect(row.getByRole("button")).toHaveCount(0);
  await expect(card(page, "Queued").locator("strong")).toHaveText("0");
  expect(posts).toEqual([removed, eligible].map(id => "/api/notifications/" + id + "/retry"));
  const mailpit = process.env.E2E_MAILPIT_URL || "http://127.0.0.1:8026";
  await expect.poll(async () => {
    const result = await request.get(mailpit + "/api/v1/search", { params: { query: tag } });
    return (await result.json()).messages.map((m: { To: { Address: string }[] }) => m.To[0].Address);
  }, { timeout: 15000 }).toEqual(["bob@e2e.local"]);
});

test("mocked notifications: final poll updates a SENT-only page and polling stops", async ({ page }) => {
  await login(page);
  await page.clock.install();
  let sent = false;
  let statsReads = 0;
  let historyReads = 0;
  await page.route("**/api/notifications/statistics", route => {
    statsReads++;
    return route.fulfill({ json: {
      totalCount: 1, statusCounts: { FAILED: 0, QUEUED: sent ? 0 : 1, SENT: sent ? 1 : 0 },
      sentPercentage: sent ? 100 : 0, failedPercentage: 0,
    } });
  });
  await page.route("**/api/notifications?*", route => {
    historyReads++;
    const content = sent ? [{
      id: 123, commentId: 4, channel: "EMAIL", status: "SENT", attempts: 0,
      user: { id: 1, username: "bob", displayName: "Bob" },
      createdAt: "2027-01-01T00:00:00Z", sentAt: "2027-01-01T00:00:05Z",
    }] : [];
    return route.fulfill({ json: { content, totalElements: content.length, page: 0, size: 5, totalPages: 1 } });
  });
  await page.goto(path + "?status=SENT");
  await expect(card(page, "Queued")).toContainText("100%");
  await expect(page.getByText("No matching notifications.")).toBeVisible();
  // Vite's React StrictMode can mount, cancel and restart initial reads.
  const initialStats = statsReads;
  const initialHistory = historyReads;
  sent = true;
  await page.clock.fastForward(5000);
  await expect(card(page, "Sent")).toContainText("100%");
  await expect(page.locator("tbody").getByText("SENT")).toBeVisible();
  await expect(page.locator("tbody button")).toHaveCount(0);
  expect([statsReads, historyReads]).toEqual([initialStats + 1, initialHistory + 1]);
  await page.clock.fastForward(15000);
  expect([statsReads, historyReads]).toEqual([initialStats + 1, initialHistory + 1]);
  const refresh = page.getByRole("button", { name: "Refresh", exact: true });
  await refresh.click();
  await expect.poll(() => [statsReads, historyReads]).toEqual([initialStats + 2, initialHistory + 2]);
});

for (const [code, message] of [
  [404, "This notification no longer exists."],
  [409, "Only failed notifications can be retried. The status has changed."],
  [500, "Retry service unavailable"],
] as const) {
  test(`mocked retry: ${code} preserves failure and prevents double submission`, async ({ page }) => {
    await login(page);
    let release!: () => void;
    const pending = new Promise<void>(resolve => { release = resolve; });
    let requests = 0;
    await page.route("**/api/notifications/*/retry", async route => {
      requests++;
      await pending;
      await route.fulfill({ status: code, json: { message: "Retry service unavailable" } });
    });
    await page.goto(path + "?status=FAILED");
    const action = page.getByRole("button", { name: /Retry notification #/ }).first();
    await action.click();
    const confirm = page.getByRole("button", { name: "Confirm retry" });
    await confirm.dblclick();
    await expect(confirm).toBeDisabled();
    await expect.poll(() => requests).toBe(1);
    release();
    await expect(page.getByText(message, { exact: true })).toBeVisible();
    await expect(page.getByRole("dialog")).toBeHidden();
    await expect(action).toBeEnabled();
    await expect(page.getByText("Notification queued for retry")).toHaveCount(0);
    expect(requests).toBe(1);
  });
}
