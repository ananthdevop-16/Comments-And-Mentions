import { expect, test } from "@playwright/test";

// Browser fixtures isolate rendering from the server's pagination and delivery state.
const user = { id: 1, username: "alice", displayName: "Alice", role: "USER" };

function comment(id: number, parentId: number | null = null) {
  return {
    id, parentId, author: user, body: "Review @alice " + id,
    createdAt: "2026-01-02T10:00:00Z", deleted: false, version: 0,
    replies: [],
  };
}

test.beforeEach(async ({ page }) => {
  await page.addInitScript(() => {
    const payload = btoa(JSON.stringify({ sub: "1", exp: Date.now() / 1000 + 3600 }));
    localStorage.setItem("comments-mentions-auth", JSON.stringify({
      state: { token: "fixture." + payload + ".fixture" }, version: 0,
    }));
  });
  const branch = {
    ...comment(46, 1),
    replies: Array.from({ length: 42 }, (_, i) => comment(i + 100, 46)),
  };
  const thread = {
    ...comment(1),
    replies: [...Array.from({ length: 44 }, (_, i) => comment(i + 2, 1)), branch],
  };
  await page.route("**/api/**", route => {
    const path = new URL(route.request().url()).pathname;
    if (path.endsWith("/users/me")) return route.fulfill({ json: user });
    if (path.endsWith("/users/resolve")) return route.fulfill({ json: { usernames: ["alice"] } });
    if (path.endsWith("/root-thread")) return route.fulfill({ json: thread });
    if (path.endsWith("/comments")) return route.fulfill({ json: {
      content: [thread, comment(99)], totalElements: 2, totalPages: 1, page: 0, size: 5,
    } });
    return route.fulfill({ json: { id: 1, title: "Reply batches", type: "TASK", commentCount: 89 } });
  });
});

test("expands in ordered batches without blocking another reply composer", async ({ page }) => {
  await page.goto("/items/task/1");
  const children = page.locator("#replies-1 > article");
  await page.getByRole("button", { name: /Show 45 replies/ }).click();
  await expect(children).toHaveCount(20);
  await expect(children.last()).toHaveId("comment-21");
  await page.getByRole("button", { name: /Reply to comment 99 / }).click();
  await expect(page.locator("#comment-99 textarea")).toBeEditable();
  await page.getByRole("button", { name: /Show more replies.*25 remaining/ }).click();
  await expect(children).toHaveCount(40);
  await page.getByRole("button", { name: /Show more replies.*5 remaining/ }).click();
  await expect(children).toHaveCount(45);
  await expect(children.last()).toHaveId("comment-46");
  await expect(page.getByText(/Show more replies/)).toHaveCount(0);
  await page.getByRole("button", { name: /Hide 45 replies/ }).click();
  await page.getByRole("button", { name: /Show 45 replies/ }).click();
  await expect(children).toHaveCount(20);
});

test("reveals only the linked path beyond both batch limits without duplicate nodes", async ({ page }) => {
  await page.goto("/items/task/1?commentId=141");
  const linked = page.locator("#comment-141");
  await expect(linked).toHaveAttribute("aria-current", "location");
  await expect(linked).toBeInViewport();
  await expect(page.locator("#replies-1 > article")).toHaveCount(21);
  await expect(page.locator("#replies-46 > article")).toHaveCount(21);
  const more = page.locator("#replies-46 > button");
  await expect(more).toContainText("21 remaining");
  await more.click();
  await expect(more).toContainText("1 remaining");
  await more.click();
  await expect(page.locator("#replies-46 > article")).toHaveCount(42);
  await expect(linked).toHaveCount(1);
  await expect(more).toHaveCount(0);
});
