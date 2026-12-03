import { flushSync } from "react-dom";

// Runs a state change inside a View Transition (theme crossfade, Latest/Top reorder) when the browser
// supports them and the user allows motion; otherwise applies it at once.
export function withViewTransition(update) {
  const reduce = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  if (!document.startViewTransition || reduce) {
    update();
    return;
  }
  document.startViewTransition(() => flushSync(update));
}
