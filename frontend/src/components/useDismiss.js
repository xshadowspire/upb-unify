import { useEffect } from "react";

// A disclosure, not an ARIA menu: Tab walks its links, and the panel closes on a click outside, on Escape (focus
// goes back to its button) or when focus leaves it. Returns the onBlur handler for the wrapper.
export default function useDismiss(open, setOpen, root, button) {
  useEffect(() => {
    if (!open) return undefined;
    function onPointer(e) {
      if (!root.current?.contains(e.target)) setOpen(false);
    }
    function onKey(e) {
      if (e.key === "Escape") {
        setOpen(false);
        button.current?.focus();
      }
    }
    document.addEventListener("pointerdown", onPointer);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("pointerdown", onPointer);
      document.removeEventListener("keydown", onKey);
    };
  }, [open, setOpen, root, button]);

  return (e) => {
    if (!e.currentTarget.contains(e.relatedTarget)) setOpen(false);
  };
}
