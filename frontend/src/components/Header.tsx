import { Coffee, History, Moon, Settings, Sun } from 'lucide-react';
import type { BackendState } from '../hooks/useBackendHealth';
import { useHistoryCount } from '../hooks/useHistoryCount';
import { useSettingsStore } from '../stores/settingsStore';
import { useUiStore } from '../stores/uiStore';

interface Props {
  backend: BackendState;
  javaVersion: string | null;
}

const PILL_CLASS: Record<BackendState, string> = {
  online:
    'border-java-200 bg-java-100 text-java-600 dark:border-java-500/40 dark:bg-java-500/15 dark:text-java-200',
  checking:
    'border-stone-200 bg-stone-100 text-stone-600 dark:border-stone-700 dark:bg-stone-800 dark:text-stone-300',
  offline:
    'border-rose-200 bg-rose-50 text-rose-700 dark:border-rose-500/40 dark:bg-rose-500/10 dark:text-rose-300',
};

const DOT_CLASS: Record<BackendState, string> = {
  online: 'bg-emerald-500',
  checking: 'bg-stone-400',
  offline: 'bg-rose-500',
};

function pillText(backend: BackendState, javaVersion: string | null): string {
  if (backend === 'online') return javaVersion ? `JDK ${javaVersion} · Backend online` : 'Backend online';
  return backend === 'checking' ? 'Connecting…' : 'Backend offline';
}

export function Header({ backend, javaVersion }: Props) {
  const theme = useSettingsStore((s) => s.theme);
  const toggleTheme = useSettingsStore((s) => s.toggleTheme);
  const toggleDrawer = useUiStore((s) => s.toggleDrawer);
  const count = useHistoryCount();

  return (
    <header className="sticky top-0 z-30 flex-none border-b border-stone-200/80 bg-paper/90 backdrop-blur-md dark:border-stone-800 dark:bg-stone-950/90">
      <div className="mx-auto flex h-16 max-w-[1700px] items-center justify-between px-4 sm:px-6">
        <div className="flex items-center gap-6">
          <a href="/" className="group flex items-center gap-2.5" aria-label="Java Jr home">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-java-500 to-java-600 text-white shadow-md shadow-java-500/20 transition-transform group-hover:scale-105">
              <Coffee className="h-5 w-5" aria-hidden="true" />
            </span>
            <span className="text-xl font-extrabold tracking-tight text-stone-900 dark:text-stone-50">
              Java<span className="text-java-500 dark:text-java-200">Jr</span>
            </span>
          </a>

          <span
            className={`hidden items-center gap-2 rounded-full border px-2.5 py-1 text-xs font-semibold sm:inline-flex ${PILL_CLASS[backend]}`}
            role="status"
          >
            <span className={`h-2 w-2 rounded-full ${DOT_CLASS[backend]}`} aria-hidden="true" />
            {pillText(backend, javaVersion)}
          </span>
        </div>

        <div className="flex items-center gap-3">
          <button className="pill-btn" onClick={() => toggleDrawer('history')} title="Saved programs (Ctrl+B)">
            <History className="h-3.5 w-3.5 text-java-500 dark:text-java-200" aria-hidden="true" />
            <span className="hidden sm:inline">Saved Programs</span>
            <span className="rounded-full bg-java-100 px-1.5 py-0.5 text-[10px] font-bold text-java-600 dark:bg-java-500/20 dark:text-java-200">
              {count}
            </span>
          </button>
          <div className="hidden h-4 w-px bg-stone-300 dark:bg-stone-700 sm:block" />
          <button
            className="pill-btn !px-2.5"
            onClick={() => toggleDrawer('settings')}
            aria-label="Open settings"
            title="Settings (Ctrl+,)"
          >
            <Settings className="h-3.5 w-3.5" aria-hidden="true" />
          </button>
          <button
            className="pill-btn !px-2.5"
            onClick={toggleTheme}
            aria-label={`Switch to ${theme === 'dark' ? 'light' : 'dark'} theme`}
            title="Toggle light/dark theme"
          >
            {theme === 'dark' ? (
              <Sun className="h-3.5 w-3.5" aria-hidden="true" />
            ) : (
              <Moon className="h-3.5 w-3.5" aria-hidden="true" />
            )}
          </button>
        </div>
      </div>
    </header>
  );
}