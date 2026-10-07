import { useEffect } from 'react';
import { commandRegistry } from './commandRegistry';

/**
 * Listens in the capture phase so shortcuts like Ctrl+S work even while Monaco has focus.
 * Browsers reserve a few combinations (Ctrl+N, Ctrl+T, Ctrl+W) that pages cannot override.
 */
export function useGlobalShortcuts(): void {
  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      const command = commandRegistry.findByShortcut(event);
      if (!command) return;
      event.preventDefault();
      event.stopPropagation();
      void commandRegistry.execute(command.id);
    };
    window.addEventListener('keydown', onKeyDown, true);
    return () => window.removeEventListener('keydown', onKeyDown, true);
  }, []);
}