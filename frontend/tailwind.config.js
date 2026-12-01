/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,jsx}"],
  theme: {
    extend: {
      colors: {
        campus: {
          50: "#eff6ff",
          100: "#dbeafe",
          700: "#1d4ed8",
          800: "#1a3f9a",
          900: "#123075",
          950: "#0b1f4d",
        },
      },
      fontFamily: {
        sans: ["Inter", "ui-sans-serif", "system-ui", "sans-serif"],
      },
    },
  },
  plugins: [],
};
