import { test, expect } from "@playwright/test";

const ADMIN_USERNAME = process.env.E2E_ADMIN_USERNAME || "admin";
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD || "Admin123!";
const MAILPIT_API = process.env.E2E_MAILPIT_URL || "http://127.0.0.1:8026";

test.describe("Notification Workflow E2E", () => {
  test("configure template, mention user in discussion, verify in history and Mailpit", async ({ page, request }) => {
    const uniqueTag = `e2e-${Date.now()}`;

    // 1. Login as ADMIN
    await page.goto("/login");
    await page.getByLabel(/username/i).fill(ADMIN_USERNAME);
    await page.getByRole("textbox", { name: "Password" }).fill(ADMIN_PASSWORD);
    await page.getByRole("button", { name: /sign in|log in|login/i }).click();
    await expect(page).not.toHaveURL(/\/login/);

    // 2. Navigate to email template configuration and update template
    await page.goto("/admin/templates");
    const subjectInput = page.getByLabel(/subject/i);
    await expect(subjectInput).toBeVisible();
    await subjectInput.fill(`E2E ${uniqueTag} {{author}} on {{itemTitle}}`);
    await page.getByRole("button", { name: /save/i }).click();
    await expect(page.getByText(/saved|updated/i).first()).toBeVisible();

    // 3. Navigate to item discussion and create comment mentioning @bob
    await page.goto("/tasks");
    await page.getByRole("row", { name: /E2E Task Alpha/i }).getByRole("link").first().click();
    const commentBox = page.getByRole("textbox").first();
    await commentBox.fill(`Please review @bob (${uniqueTag})`);
    await page.getByRole("button", { name: /^post/i }).first().click();
    await expect(
      page.getByRole("region", { name: "Comment threads" }).getByText(`Please review @bob (${uniqueTag})`)
    ).toBeVisible();

    // 4. Poll Mailpit until the email arrives
    await expect
      .poll(
        async () => {
          const res = await request.get(`${MAILPIT_API}/api/v1/messages`);
          const data = await res.json();
          const msgs = data.messages || [];
          return msgs.some((m: { Subject?: string }) => m.Subject?.includes(uniqueTag));
        },
        { timeout: 15000 }
      )
      .toBe(true);

    // 5. Navigate to notification history and verify SENT status
    await page.goto("/admin/notifications");
    const newest = page.getByRole("table").locator("tbody tr").first();
    await expect(newest.getByText("@bob", { exact: true })).toBeVisible();
    await expect(newest.getByText("SENT", { exact: true })).toBeVisible();
  });
});
