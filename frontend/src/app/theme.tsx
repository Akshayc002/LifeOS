import { useEffect } from "react";
import type { ThemeMode } from "@/lib/api";

const THEME_CACHE_KEY = "lifeos.theme";

export function readCachedTheme(): ThemeMode {
  try {
    const stored = localStorage.getItem(THEME_CACHE_KEY);
    if (stored === "light" || stored === "dark" || stored === "system") {
      return stored;
    }
  } catch {
    // Ignore storage errors in restricted contexts
  }
  return "system";
}

export function applyThemeToDocument(theme: ThemeMode) {
  try {
    localStorage.setItem(THEME_CACHE_KEY, theme);
  } catch {
    // Ignore storage errors
  }

  const root = document.documentElement;
  const prefersDark =
    typeof window !== "undefined" &&
    typeof window.matchMedia === "function" &&
    window.matchMedia("(prefers-color-scheme: dark)").matches;

  const isDark = theme === "dark" || (theme === "system" && prefersDark);
  root.classList.toggle("dark", isDark);
}

export function useThemeSync(theme: ThemeMode) {
  useEffect(() => {
    applyThemeToDocument(theme);

    if (theme !== "system" || typeof window === "undefined" || typeof window.matchMedia !== "function") {
      return;
    }

    const media = window.matchMedia("(prefers-color-scheme: dark)");
    const onChange = () => applyThemeToDocument("system");
    media.addEventListener("change", onChange);
    return () => media.removeEventListener("change", onChange);
  }, [theme]);
}
