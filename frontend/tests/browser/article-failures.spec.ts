import { test, expect } from "@playwright/test";

test("media recycle bin restores an image without publishing it", async ({
  page,
}) => {
  let removed = true;
  const image = {
    id: "12345678-1234-4234-8234-123456789abc",
    name: "photo.png",
    contentType: "image/png",
    size: 100,
    inUse: false,
  };
  await page.route("**/api/csrf", (route) =>
    route.fulfill({ json: { token: "test" } }),
  );
  await page.route("**/api/admin/articles", (route) =>
    route.fulfill({ json: [] }),
  );
  await page.route("**/api/admin/media/trash", (route) =>
    route.fulfill({ json: removed ? [image] : [] }),
  );
  await page.route("**/api/admin/media/*/restore", (route) => {
    removed = false;
    return route.fulfill({ status: 204 });
  });
  await page.route("**/api/admin/media", (route) =>
    route.fulfill({ json: removed ? [] : [image] }),
  );
  await page.route(
    "**/api/admin/media/12345678-1234-4234-8234-123456789abc",
    (route) => route.fulfill({ status: 404 }),
  );
  await page.goto("/admin");
  await expect(page.getByRole("button", { name: "打开媒体库" })).toBeVisible();
  await page.getByRole("button", { name: "打开媒体库" }).click();
  await page.getByRole("button", { name: "回收站" }).click();
  await expect(page.getByText("photo.png")).toBeVisible();
  await page.getByRole("button", { name: "恢复", exact: true }).click();
  await expect(
    page.getByText("图片已恢复到媒体库，仍需发布引用它的内容才会公开。"),
  ).toBeVisible();
  await page.getByRole("button", { name: "媒体库", exact: true }).click();
  await expect(page.getByText("photo.png")).toBeVisible();
});

test("failed save preserves input and reports failure", async ({ page }) => {
  await page.route("**/api/csrf", (route) =>
    route.fulfill({ json: { token: "test" } }),
  );
  await page.route("**/api/admin/articles", (route) => {
    if (route.request().method() === "POST")
      return route.fulfill({
        status: 503,
        json: { error: "database_unavailable" },
      });
    return route.fulfill({ json: [] });
  });
  await page.goto("/admin");
  await expect(page.getByRole("button", { name: "新建文章" })).toBeVisible();
  await page.getByLabel("文章网址（英文）").fill("failed-save");
  await page.getByLabel("标题", { exact: true }).fill("未保存的标题");
  await page.getByLabel("摘要").fill("摘要");
  await page.getByLabel("分类").fill("分类");
  await page.getByLabel("正文 · Markdown").fill("保留正文");
  await page.getByRole("button", { name: "保存草稿" }).click();
  await expect(page.locator(".save-feedback")).toContainText("操作失败");
  await expect(page.getByLabel("标题", { exact: true })).toHaveValue(
    "未保存的标题",
  );
  await expect(page.getByLabel("正文 · Markdown")).toHaveValue("保留正文");
});

test("successful save reports when list refresh fails", async ({ page }) => {
  let reads = 0;
  await page.route("**/api/csrf", (route) =>
    route.fulfill({ json: { token: "test" } }),
  );
  await page.route("**/api/admin/articles", (route) => {
    if (route.request().method() === "POST")
      return route.fulfill({
        status: 201,
        json: {
          id: 1,
          version: 0,
          slug: "saved",
          title: "保存",
          excerpt: "摘要",
          category: "分类",
          tags: [],
          body: "正文",
          published: false,
        },
      });
    reads++;
    return reads === 1
      ? route.fulfill({ json: [] })
      : route.fulfill({ status: 503, json: { error: "database_unavailable" } });
  });
  await page.goto("/admin");
  await expect(page.getByRole("button", { name: "新建文章" })).toBeVisible();
  await page.getByLabel("文章网址（英文）").fill("saved");
  await page.getByLabel("标题", { exact: true }).fill("保存");
  await page.getByLabel("摘要").fill("摘要");
  await page.getByLabel("分类").fill("分类");
  await page.getByLabel("正文 · Markdown").fill("正文");
  await page.getByRole("button", { name: "保存草稿" }).click();
  await expect(page.locator(".save-feedback")).toContainText(
    "草稿已保存，但文章列表刷新失败",
  );
});
