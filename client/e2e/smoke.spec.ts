import { test, expect } from "@playwright/test";

const ADMIN_USERNAME = process.env.E2E_ADMIN_USERNAME || "admin";
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD || "Admin123!";

test.describe("E2E Smoke Test", () => {
  test("login page loads, user logs in, sees protected page, and logs out", async ({ page }) => {
    await page.goto("/login");

    await expect(page.getByLabel(/username/i)).toBeVisible();
    await expect(page.getByRole("textbox", { name: "Password" })).toBeVisible();

    await page.getByLabel(/username/i).fill(ADMIN_USERNAME);
    await page.getByRole("textbox", { name: "Password" }).fill(ADMIN_PASSWORD);
    await page.getByRole("button", { name: /sign in|log in|login/i }).click();

    await expect(page).not.toHaveURL(/\/login/);
    await expect(page.getByText(/admin/i).first()).toBeVisible();

    await page.getByRole("link", { name: "Open profile" }).click();
    await page.getByRole("button", { name: /logout|log out|sign out/i }).click();
    await expect(page).toHaveURL(/\/login/);
  });
});
