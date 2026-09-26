import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";
import path from "path";
import { fileURLToPath } from "url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: {
      "@": path.resolve(__dirname, "./src"),
    },
  },
  test: {
    environment: "jsdom",
    globals: true,
    exclude: ["**/node_modules/**", "**/dist/**", "**/.claude/**", "**/.git/**"],
    setupFiles: ["./src/test/setup.ts"],
    env: {
      // A real, well-formed value so any test file that imports
      // sanitizeNoteContent.ts transitively (e.g. via NotesEditor.tsx)
      // without mocking "@/config" doesn't hit the module-load validation
      // sanitizeNoteContent.ts now performs on NOTES_IMAGE_URL_PREFIX.
      // Files that need a specific/invalid value for their own assertions
      // (sanitizeNoteContent.test.ts) override it via vi.mock("@/config", ...).
      VITE_NOTES_IMAGE_URL_PREFIX: "https://notes-images.test/notes-images/",
    },
  },
});
