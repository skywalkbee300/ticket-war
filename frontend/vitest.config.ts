import path from "node:path";
import { defineConfig } from "vitest/config";

const frontendMinLineCoverage = Number(process.env.FRONTEND_MIN_LINE_COVERAGE ?? 60);

export default defineConfig({
  resolve: {
    alias: {
      "@": path.resolve(__dirname, "./src"),
    },
  },
  test: {
    environment: "jsdom",
    setupFiles: ["src/test/setup.ts"],
    include: ["src/**/*.test.ts", "src/**/*.test.tsx"],
    coverage: {
      provider: "v8",
      reportsDirectory: "coverage",
      reporter: ["text", "html", "lcov", "json-summary"],
      include: ["src/**/*.{ts,tsx}"],
      exclude: [
        "src/**/*.test.{ts,tsx}",
        "src/test/**",
        "src/main.tsx",
        "src/App.tsx",
        "src/pages/**",
        "src/app/router/**",
        "src/**/config/**",
        "src/**/migrations/**",
      ],
      thresholds: {
        lines: frontendMinLineCoverage,
        statements: frontendMinLineCoverage,
        functions: 30,
        branches: 40,
      },
    },
  },
});
