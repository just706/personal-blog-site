import { test, expect } from "@playwright/test";
import { mkdir, writeFile } from "node:fs/promises";

test("public routes render SSR content and return real 404s", async ({
  request,
}) => {
  for (const route of ["/", "/projects", "/blog", "/about", "/admin"]) {
    const response = await request.get(route);
    expect(response.status(), route).toBe(200);
    expect(await response.text(), route).toContain("<h1");
  }
  for (const route of [
    "/blog/does-not-exist",
    "/projects/does-not-exist",
    "/unknown",
  ])
    expect((await request.get(route)).status(), route).toBe(404);
});

test("home scene pauses offscreen and respects explicit pause across visibility changes", async ({
  page,
}) => {
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));
  page.on("console", (message) => {
    if (message.type() === "warning" && /hydration/i.test(message.text()))
      errors.push(message.text());
  });
  await page.addInitScript(() => {
    const metrics = { lcp: 0, cls: 0 };
    Object.assign(window, { __previewMetrics: metrics });
    new PerformanceObserver((list) => {
      for (const item of list.getEntries()) metrics.lcp = item.startTime;
    }).observe({ type: "largest-contentful-paint", buffered: true });
    new PerformanceObserver((list) => {
      for (const item of list.getEntries() as (PerformanceEntry & {
        hadRecentInput: boolean;
        value: number;
      })[])
        if (!item.hadRecentInput) metrics.cls += item.value;
    }).observe({ type: "layout-shift", buffered: true });
  });
  await page.goto("/");
  const scene = page.locator(".hero-scene");
  await expect(scene).toHaveAttribute("data-scene-state", "ready");
  await expect(scene).toHaveAttribute("data-animating", "true");
  await mkdir("../work/l0", { recursive: true });
  await page.screenshot({
    path: "../work/l0/home-desktop.png",
    fullPage: true,
  });
  const metrics = await page.evaluate(() => ({
    ...(window as unknown as { __previewMetrics: { lcp: number; cls: number } })
      .__previewMetrics,
    userAgent: navigator.userAgent,
    viewport: { width: innerWidth, height: innerHeight, dpr: devicePixelRatio },
    navigation: performance.getEntriesByType("navigation")[0]?.toJSON(),
  }));
  await writeFile(
    "../work/l0/performance.json",
    JSON.stringify(
      {
        capturedAt: new Date().toISOString(),
        mode: "local production build, Edge headless, no network or CPU throttling; not field data",
        ...metrics,
      },
      null,
      2,
    ),
  );
  await page.evaluate(() => {
    Object.defineProperty(document, "hidden", {
      configurable: true,
      get: () => true,
    });
    document.dispatchEvent(new Event("visibilitychange"));
  });
  await expect(scene).toHaveAttribute("data-animating", "false");
  await page.evaluate(() => {
    Reflect.deleteProperty(document, "hidden");
    document.dispatchEvent(new Event("visibilitychange"));
  });
  await expect(scene).toHaveAttribute("data-animating", "true");
  await page.locator(".site-footer").scrollIntoViewIfNeeded();
  await expect(scene).toHaveAttribute("data-animating", "false");
  await scene.scrollIntoViewIfNeeded();
  await expect(scene).toHaveAttribute("data-animating", "true");
  await page.getByRole("button", { name: "暂停主视觉" }).click();
  await expect(scene).toHaveAttribute("data-animating", "false");
  await page.locator(".site-footer").scrollIntoViewIfNeeded();
  await scene.scrollIntoViewIfNeeded();
  await expect(scene).toHaveAttribute("data-animating", "false");
  await page.getByRole("button", { name: "播放主视觉" }).click();
  await page.emulateMedia({ reducedMotion: "reduce" });
  await expect(scene).toHaveAttribute("data-animating", "false");
  await page.emulateMedia({ reducedMotion: "no-preference" });
  await expect(scene).toHaveAttribute("data-animating", "true");
  await page.evaluate(() => {
    const canvas = document.querySelector(
      ".scene-canvas canvas",
    ) as HTMLCanvasElement;
    const gl = canvas.getContext("webgl2")!;
    gl.getExtension("WEBGL_lose_context")!.loseContext();
  });
  await expect(scene).toHaveAttribute("data-scene-state", "static");
  await expect(page.locator(".scene-fallback")).toBeVisible();
  expect(errors).toEqual([]);
});

test("repeated navigation removes canvases and initial reduced motion stays static", async ({
  page,
}) => {
  await page.addInitScript(() => {
    // 包装真实 WebGL 方法；显式删除和销毁上下文都会释放 GPU 资源。
    const resources: Record<string, Map<unknown, WebGL2RenderingContext>> = {};
    const prototype = WebGL2RenderingContext.prototype as unknown as Record<
      string,
      (...args: unknown[]) => unknown
    >;
    for (const kind of ["Buffer", "Texture", "Program", "VertexArray"]) {
      const live = new Map<unknown, WebGL2RenderingContext>();
      resources[kind] = live;
      const create = prototype[`create${kind}`]!;
      const remove = prototype[`delete${kind}`]!;
      prototype[`create${kind}`] = function (...args) {
        const resource = create.apply(this, args);
        if (resource)
          live.set(resource, this as unknown as WebGL2RenderingContext);
        return resource;
      };
      prototype[`delete${kind}`] = function (...args) {
        live.delete(args[0]);
        return remove.apply(this, args);
      };
    }
    Object.assign(window, { __gpuResources: resources });
  });
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/");
  for (let i = 0; i < 3; i++) {
    await expect(page.locator(".hero-scene")).toHaveAttribute(
      "data-scene-state",
      "ready",
    );
    await expect(page.locator(".hero-scene")).toHaveAttribute(
      "data-animating",
      "false",
    );
    await expect(page.locator("canvas")).toHaveCount(1);
    const activeBuffers = await page.evaluate(
      () =>
        (
          window as unknown as {
            __gpuResources: Record<
              string,
              Map<unknown, WebGL2RenderingContext>
            >;
          }
        ).__gpuResources.Buffer!.size,
    );
    expect(activeBuffers).toBeGreaterThan(0);
    await page.getByRole("link", { name: "阅读文章", exact: true }).click();
    await expect(page).toHaveURL(/\/blog$/);
    await expect(page.locator("canvas")).toHaveCount(0);
    const remaining = await page.evaluate(() =>
      Object.fromEntries(
        Object.entries(
          (
            window as unknown as {
              __gpuResources: Record<
                string,
                Map<unknown, WebGL2RenderingContext>
              >;
            }
          ).__gpuResources,
        ).map(([key, resources]) => [
          key,
          [...resources.values()].filter((context) => !context.isContextLost())
            .length,
        ]),
      ),
    );
    expect(remaining).toEqual({
      Buffer: 0,
      Texture: 0,
      Program: 0,
      VertexArray: 0,
    });
    await page.getByRole("link", { name: "just706 首页" }).click();
  }
});

test("unavailable WebGL keeps static art and navigation usable", async ({
  page,
}) => {
  await page.addInitScript(() => {
    const original = HTMLCanvasElement.prototype.getContext;
    HTMLCanvasElement.prototype.getContext = function (
      type: string,
      ...args: unknown[]
    ) {
      if (type.includes("webgl")) return null;
      return original.apply(this, [type, ...args] as Parameters<
        typeof original
      >);
    } as typeof original;
  });
  await page.goto("/");
  await expect(page.locator(".hero-scene")).toHaveAttribute(
    "data-scene-state",
    "static",
  );
  await expect(page.locator(".scene-fallback")).toBeVisible();
  await page.getByRole("link", { name: "探索项目" }).click();
  await expect(page.getByRole("heading", { level: 1 })).toContainText("把想法");
});

test("article search reports no results for a missing title", async ({
  page,
}) => {
  await page.goto("/blog");
  await page.waitForLoadState("networkidle");
  await page
    .getByRole("searchbox", { name: "搜索文章" })
    .fill("no-such-article-7ccf425a");
  await expect(
    page.getByRole("heading", { name: "还没有找到这篇文章" }),
  ).toBeVisible();
  await page.getByRole("button", { name: "清除筛选" }).click();
  await expect(page.getByRole("searchbox")).toHaveValue("");
});

test("admin requests author authentication", async ({ page }) => {
  await page.goto("/admin");
  await expect(page.getByLabel("本地开发密码")).toBeVisible();
  await expect(page.getByRole("button", { name: "登录" })).toBeVisible();
});

test("mobile pages fit viewport and keyboard navigation has visible focus", async ({
  page,
}) => {
  await page.setViewportSize({ width: 390, height: 844 });
  for (const path of ["/", "/projects", "/blog", "/about", "/admin"]) {
    await page.goto(path);
    await expect(page.locator("h1")).toBeVisible();
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth > innerWidth + 1,
    );
    expect(overflow, path).toBe(false);
    if (path === "/") {
      await expect(page.locator(".hero-scene")).toHaveAttribute(
        "data-scene-state",
        /ready|static/,
      );
      await page.screenshot({
        path: "../work/l0/home-mobile.png",
        fullPage: true,
      });
    }
  }
  await page.goto("/");
  await page.getByRole("button", { name: "切换导航" }).click();
  await page
    .getByRole("navigation", { name: "手机导航" })
    .getByRole("link", { name: "文章" })
    .click();
  await expect(page).toHaveURL(/\/blog$/);
  await page.goto("/");
  await page.keyboard.press("Tab");
  await expect(page.getByRole("link", { name: "跳转到正文" })).toBeFocused();
  await page.keyboard.press("Enter");
  await page.keyboard.press("Tab");
  await expect(
    page.getByRole("link", { name: "探索项目", exact: true }),
  ).toBeFocused();
  expect(
    await page
      .getByRole("link", { name: "探索项目", exact: true })
      .evaluate((el) => getComputedStyle(el).outlineStyle),
  ).toBe("solid");
});
