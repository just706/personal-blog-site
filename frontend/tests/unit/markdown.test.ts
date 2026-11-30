import test from "node:test";
import assert from "node:assert/strict";
import { renderMarkdown } from "../../app/utils/markdown.ts";

test("reader renders headings and unique navigable anchors", () => {
  const result = renderMarkdown("## 发布规则\n\n正文\n\n## 发布规则");
  assert.deepEqual(result.headings, [
    { id: "section-1", text: "发布规则" },
    { id: "section-2", text: "发布规则" },
  ]);
  assert.match(result.html, /<h2 id="section-1">发布规则<\/h2>/);
});

test("editor preview cannot execute raw HTML or javascript links", () => {
  const result = renderMarkdown(
    "<img src=x onerror=alert(1)>\n\n[打开](javascript:alert(1))\n\n<script>alert(1)</script>",
  );
  assert.doesNotMatch(result.html, /<(img|script)|href="javascript:/i);
  assert.match(result.html, /&lt;img/);
});

test("code remains literal, highlighted and never becomes markup", () => {
  const result = renderMarkdown('```java\nString value = "<img src=x>";\n```');
  assert.match(result.html, /<pre/);
  assert.match(result.html, /hljs/);
  assert.doesNotMatch(result.html, /<img/);
});

test("images allow only site media URLs and reject external or executable URLs", () => {
  const id = "12345678-1234-4234-8234-123456789abc";
  const result = renderMarkdown(
    `![ok](/api/media/${id}) ![bad](https://example.com/a.png) ![bad](javascript:alert(1))`,
  );
  assert.match(result.html, new RegExp(`<img src="/api/media/${id}"`));
  assert.doesNotMatch(result.html, /https:\/\/example|src="javascript:/);
});
