export default defineNuxtConfig({
  compatibilityDate: "2026-11-25",
  devtools: { enabled: false },
  css: ["~/assets/main.css"],
  runtimeConfig: {
    // L1 接入后端时使用；L0 页面仅从本地示例数据读取内容。
    backendInternalUrl: "http://127.0.0.1:8080",
    public: { siteUrl: "http://127.0.0.1:3000" },
  },
  app: {
    head: {
      htmlAttrs: { lang: "zh-CN" },
      title: "just706 — 代码、思考与探索",
      meta: [
        {
          name: "description",
          content: "just706 的个人技术空间。记录代码、项目与持续探索的过程。",
        },
        { name: "theme-color", content: "#080e14" },
        { name: "robots", content: "noindex, nofollow" },
      ],
      link: [{ rel: "icon", type: "image/svg+xml", href: "/favicon.svg" }],
    },
  },
  typescript: { strict: true },
});
