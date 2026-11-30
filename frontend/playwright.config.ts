import { defineConfig } from "@playwright/test";
export default defineConfig({
  testDir: "./tests/browser",
  use: {
    baseURL: "http://127.0.0.1:4173",
    channel: "msedge",
    viewport: { width: 1440, height: 1000 },
    launchOptions: { args: ["--enable-unsafe-swiftshader"] },
  },
  workers: 1,
  webServer: {
    command: "node .output/server/index.mjs",
    url: "http://127.0.0.1:4173",
    reuseExistingServer: false,
    timeout: 60000,
    env: { HOST: "127.0.0.1", PORT: "4173" },
  },
});
