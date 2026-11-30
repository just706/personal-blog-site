import MarkdownIt from "markdown-it";
import hljs from "highlight.js/lib/core";
import java from "highlight.js/lib/languages/java";
import javascript from "highlight.js/lib/languages/javascript";
import typescript from "highlight.js/lib/languages/typescript";
import json from "highlight.js/lib/languages/json";

hljs.registerLanguage("java", java);
hljs.registerLanguage("javascript", javascript);
hljs.registerLanguage("typescript", typescript);
hljs.registerLanguage("json", json);

export function renderMarkdown(
  source: string,
  previewImages: Record<string, string> = {},
) {
  const headings: { id: string; text: string }[] = [];
  const md = new MarkdownIt({
    html: false,
    linkify: false,
    typographer: true,
    highlight(code, language) {
      if (language && hljs.getLanguage(language))
        return hljs.highlight(code, { language, ignoreIllegals: true }).value;
      return "";
    },
  });
  const tokens = md.parse(source, {});
  const mediaUrl =
    /^\/api\/media\/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
  for (const token of tokens) {
    for (const child of token.children ?? []) {
      if (child.type !== "image") continue;
      const src = String(child.attrGet("src") ?? "");
      if (!mediaUrl.test(src)) {
        child.type = "text";
        child.tag = "";
        child.content = "[图片不可用]";
        child.children = null;
      } else if (previewImages[src]?.startsWith("blob:")) {
        child.attrSet("src", previewImages[src]!);
      }
    }
  }
  for (let i = 0; i < tokens.length; i++) {
    const token = tokens[i]!;
    if (token.type === "heading_open") {
      const id = `section-${headings.length + 1}`;
      const text =
        tokens[i + 1]?.children
          ?.filter((t) => t.type === "text" || t.type === "code_inline")
          .map((t) => t.content)
          .join("") || "";
      token.attrSet("id", id);
      headings.push({ id, text });
    }
  }
  return { html: md.renderer.render(tokens, md.options, {}), headings };
}
