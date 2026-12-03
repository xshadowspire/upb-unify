/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,jsx}"],
  darkMode: "class",
  theme: {
    extend: {
      // Colors come from CSS variables in index.css, so every utility follows the light/dark theme.
      colors: {
        surface: "var(--surface)",
        "surface-muted": "var(--surface-muted)",
        fg: "var(--foreground)",
        muted: "var(--muted-foreground)",
        line: "var(--border)",
      },
      fontFamily: {
        sans: ["Archivo", "ui-sans-serif", "system-ui", "sans-serif"],
      },
    },
  },
  plugins: [],
};
