import { useState } from "react";
import { Moon, Sun } from "lucide-react";
import { withViewTransition } from "../utils/motion";

// Two-state toggle. The first visit follows the OS setting (see the script in index.html); a click is remembered.
export default function ThemeToggle() {
  const [dark, setDark] = useState(() => document.documentElement.classList.contains("dark"));

  function toggle() {
    const next = !dark;
    withViewTransition(() => {
      const root = document.documentElement;
      root.classList.add("theme-switching");
      root.classList.toggle("dark", next);
      void root.offsetHeight; // flush the new colours while transitions are off, so none start when they come back
      root.classList.remove("theme-switching");
      const surface = getComputedStyle(root).getPropertyValue("--surface").trim();
      document.querySelector('meta[name="theme-color"]')?.setAttribute("content", surface);
      try {
        localStorage.setItem("theme", next ? "dark" : "light");
      } catch {
        // Private mode: the theme still switches, it just is not remembered.
      }
      setDark(next);
    });
  }

  const label = dark ? "Switch to light theme" : "Switch to dark theme";
  return (
    <button type="button" className="icon-btn" onClick={toggle} aria-label={label} title={label}>
      {dark ? <Sun size={20} strokeWidth={1.75} aria-hidden="true" /> : <Moon size={20} strokeWidth={1.75} aria-hidden="true" />}
    </button>
  );
}
