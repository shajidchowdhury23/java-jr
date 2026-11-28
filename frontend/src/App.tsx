import { useEffect } from 'react';
import { registerAppCommands } from './commands/registerAppCommands';
import { useGlobalShortcuts } from './commands/useGlobalShortcuts';
import { ControlBar } from './components/ControlBar';
import { DialogHost } from './components/DialogHost';
import { Drawer } from './components/Drawer';
import { EditorCard } from './components/EditorCard';
import { Header } from './components/Header';
import { TerminalCard } from './components/TerminalCard';
import { Toast } from './components/Toast';
import { useBackendHealth } from './hooks/useBackendHealth';
import { startDraftPersistence } from './stores/draftPersistence';
import { useSettingsStore } from './stores/settingsStore';
import { applyTheme } from './utils/theme';

export default function App() {
  const theme = useSettingsStore((s) => s.theme);
  const { state, javaVersion } = useBackendHealth();

  useEffect(() => {
    applyTheme(theme);
  }, [theme]);

  useEffect(() => registerAppCommands(), []);
  useEffect(() => startDraftPersistence(), []);
  useGlobalShortcuts();

  return (
    <div className="flex min-h-dvh flex-col desktop:h-dvh">
      <Header backend={state} javaVersion={javaVersion} />

      <main className="mx-auto flex w-full max-w-[1700px] flex-1 flex-col gap-4 px-4 py-4 sm:px-6 desktop:min-h-0">
        <ControlBar />
        <div className="grid grid-cols-1 gap-4 desktop:min-h-0 desktop:flex-1 desktop:grid-cols-2 desktop:grid-rows-[minmax(0,1fr)]">
          <EditorCard />
          <TerminalCard />
        </div>
      </main>

      <Drawer />
      <DialogHost />
      <Toast inDrawer={false} />
    </div>
  );
}