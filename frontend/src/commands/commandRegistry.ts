export interface Command {
    id: string;
    title: string;
    /** e.g. "Ctrl+S", "Ctrl+Shift+P". Ctrl also matches Cmd on macOS. */
    shortcut?: string;
    run: () => void | Promise<void>;
  }
  
  export interface ShortcutEvent {
    key: string;
    ctrlKey: boolean;
    metaKey: boolean;
    shiftKey: boolean;
    altKey: boolean;
  }
  
  export function matchesShortcut(event: ShortcutEvent, shortcut: string): boolean {
    const parts = shortcut.split('+').map((p) => p.trim().toLowerCase());
    const key = parts[parts.length - 1];
    const modifiers = new Set(parts.slice(0, -1));
    const wantsCtrl = modifiers.has('ctrl') || modifiers.has('cmd');
    return (
      event.key.toLowerCase() === key &&
      (event.ctrlKey || event.metaKey) === wantsCtrl &&
      event.shiftKey === modifiers.has('shift') &&
      event.altKey === modifiers.has('alt')
    );
  }
  
  export class CommandRegistry {
    private readonly commands = new Map<string, Command>();
  
    /** Registers a command and returns a function that unregisters it. */
    register(command: Command): () => void {
      if (this.commands.has(command.id)) {
        throw new Error(`Command already registered: ${command.id}`);
      }
      if (command.shortcut) {
        const clash = this.list().find(
          (c) => c.shortcut?.toLowerCase() === command.shortcut!.toLowerCase(),
        );
        if (clash) {
          throw new Error(`Shortcut ${command.shortcut} is already used by ${clash.id}`);
        }
      }
      this.commands.set(command.id, command);
      return () => {
        this.commands.delete(command.id);
      };
    }
  
    list(): Command[] {
      return [...this.commands.values()];
    }
  
    async execute(id: string): Promise<void> {
      const command = this.commands.get(id);
      if (!command) {
        throw new Error(`Unknown command: ${id}`);
      }
      await command.run();
    }
  
    findByShortcut(event: ShortcutEvent): Command | undefined {
      return this.list().find((c) => c.shortcut && matchesShortcut(event, c.shortcut));
    }
  }
  
  export const commandRegistry = new CommandRegistry();