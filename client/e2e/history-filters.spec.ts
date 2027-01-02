import { test, expect } from "@playwright/test";

const ADMIN_USERNAME = process.env.E2E_ADMIN_USERNAME || "admin";
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD || "Admin123!";

test.describe("Notification History Filters E2E", () => {
  test.beforeEach(async ({ page }) => {
    await page.goto("/login");
    await page.getByLabel(/username/i).fill(ADMIN_USERNAME);
    await page.getByRole("textbox", { name: "Password" }).fill(ADMIN_PASSWORD);
    await page.getByRole("button", { name: /sign in|log in|login/i }).click();
    await expect(page).not.toHaveURL(/\/login/);
    await page.goto("/admin/notifications");
    await expect(page).toHaveURL(/\/admin\/notifications/);
  });

  test("filters by status, clears filters, and handles empty results", async ({ page }) => {
    const table = page.getByRole("table").locator("tbody");
    await expect(table.getByText("SENT").first()).toBeVisible();
    await expect(table.getByText("FAILED").first()).toBeVisible();

    // Filter by FAILED status
    const statusFilter = page.getByLabel(/status/i).first();
    await expect(statusFilter).toBeVisible();
    await statusFilter.click();
    const failedOption = page.getByRole("option", { name: /FAILED/i });
    await expect(failedOption).toBeVisible();
    await failedOption.click();
    await page.getByRole("button", { name: "Apply filters" }).click();

    await expect(table.getByText("FAILED").first()).toBeVisible();
    await expect(table.getByText("SENT")).toHaveCount(0);

    // Clear filters and verify both statuses return
    const clearBtn = page.getByRole("button", { name: "Reset filters" });
    await expect(clearBtn).toBeVisible();
    await clearBtn.click();

    await expect(table.getByText("SENT").first()).toBeVisible();
    await expect(table.getByText("FAILED").first()).toBeVisible();
  });

  test("filters by QUEUED status showing empty results", async ({ page }) => {
    const statusFilter = page.getByLabel(/status/i).first();
    await expect(statusFilter).toBeVisible();
    await statusFilter.click();
    const queuedOption = page.getByRole("option", { name: /QUEUED/i });
    await expect(queuedOption).toBeVisible();
    await queuedOption.click();
    await page.getByRole("button", { name: "Apply filters" }).click();

    await expect(page).toHaveURL(/status=QUEUED/);
    await expect(page.getByText("No matching notifications.")).toBeVisible();
    const table = page.getByRole("table").locator("tbody");
    await expect(table.getByText("SENT")).toHaveCount(0);
    await expect(table.getByText("FAILED")).toHaveCount(0);
  });
});
