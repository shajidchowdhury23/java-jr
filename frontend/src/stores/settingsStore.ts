import { create } from 'zustand';
import { persist } from 'zustand/middleware';

export type Theme = 'dark' | 'light';

interface SettingsState {
  theme: Theme;
  fontSize: number;
  minimap: boolean;
  wordWrap: boolean;
  setTheme: (theme: Theme) => void;
  toggleTheme: () => void;
  setFontSize: (size: number) => void;
  setMinimap: (enabled: boolean) => void;
  setWordWrap: (enabled: boolean) => void;
}

/** Light by default (matches the design); dark only if the OS asks for it. */
function preferredTheme(): Theme {
  return typeof window !== 'undefined' && window.matchMedia?.('(prefers-color-scheme: dark)').matches
    ? 'dark'
    : 'light';
}

export const useSettingsStore = create<SettingsState>()(
  persist(
    (set) => ({
      theme: preferredTheme(),
      fontSize: 14,
      minimap: true,
      wordWrap: false,
      setTheme: (theme) => set({ theme }),
      toggleTheme: () => set((s) => ({ theme: s.theme === 'dark' ? 'light' : 'dark' })),
      setFontSize: (fontSize) => set({ fontSize: Math.min(32, Math.max(10, fontSize)) }),
      setMinimap: (minimap) => set({ minimap }),
      setWordWrap: (wordWrap) => set({ wordWrap }),
    }),
    {
      name: 'javajr.settings',
      version: 1,
      partialize: (s) => ({
        theme: s.theme,
        fontSize: s.fontSize,
        minimap: s.minimap,
        wordWrap: s.wordWrap,
      }),
    },
  ),
);