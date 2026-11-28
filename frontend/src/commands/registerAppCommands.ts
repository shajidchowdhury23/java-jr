import { beautifyCurrentCode, downloadCurrentSource, newDocument, saveCurrentDocument } from '../app/documentActions';
import { getEditor } from '../editor/editorRef';
import { extensionRegistry } from '../extensions/registry';
import { debugProgram, runProgram, stopProgram } from '../execution/runner';
import { useSettingsStore } from '../stores/settingsStore';
import { useTerminalStore } from '../stores/terminalStore';
import { useUiStore } from '../stores/uiStore';
import { commandRegistry, type Command } from './commandRegistry';

function buildCommands(): Command[] {
  const ui = () => useUiStore.getState();
  return [
    { id: 'run.start', title: 'Run: Run Program', shortcut: 'F5', run: runProgram },
    { id: 'run.debug', title: 'Run: Debug Program (find problems)', shortcut: 'F6', run: debugProgram },
    { id: 'run.stop', title: 'Run: Stop Program', shortcut: 'Shift+F5', run: stopProgram },
    { id: 'edit.beautify', title: 'Edit: Beautify Code', shortcut: 'Shift+Alt+F', run: beautifyCurrentCode },
    {
      id: 'edit.addImports',
      title: 'Edit: Add Missing Imports',
      shortcut: 'Shift+Alt+O',
      run: async () => {
        const { applyMissingImports } = await import('../editor/autoImports');
        if (applyMissingImports({ force: true }) === 0) ui().flash('No imports to add');
      },
    },
    { id: 'file.save', title: 'File: Save to History', shortcut: 'Ctrl+S', run: saveCurrentDocument },
    { id: 'file.new', title: 'File: New Program', run: newDocument },
    { id: 'file.download', title: 'File: Download .java', run: downloadCurrentSource },
    { id: 'view.toggleHistory', title: 'View: Saved Programs', shortcut: 'Ctrl+B', run: () => ui().toggleDrawer('history') },
    { id: 'view.toggleTheme', title: 'View: Toggle Light/Dark Theme', run: () => useSettingsStore.getState().toggleTheme() },
    { id: 'history.search', title: 'History: Search Saved Programs', shortcut: 'Ctrl+P', run: () => ui().focusHistorySearch() },
    { id: 'settings.open', title: 'Preferences: Open Settings', shortcut: 'Ctrl+,', run: () => ui().openDrawer('settings') },
    { id: 'terminal.clear', title: 'Terminal: Clear', run: () => useTerminalStore.getState().clear() },
    {
      id: 'palette.open',
      title: 'View: Command Palette',
      shortcut: 'Ctrl+Shift+P',
      run: () => {
        void getEditor()?.getAction('editor.action.quickCommand')?.run();
      },
    },
  ];
}

/** Registers the app's commands plus those contributed by extensions; returns a function that removes them. */
export function registerAppCommands(): () => void {
  const commands = [...buildCommands(), ...extensionRegistry.commands()];
  const disposers = commands.map((command) => commandRegistry.register(command));
  return () => disposers.forEach((dispose) => dispose());
}