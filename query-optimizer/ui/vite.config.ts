import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// În dezvoltare (npm run dev), /api merge la server.py; după npm run build, server.py servește chiar dist/.
export default defineConfig({
  plugins: [react()],
  server: { port: 5174, proxy: { "/api": "http://127.0.0.1:8077" } },
});
