import type { Command } from '../commands/commandRegistry';
import type { JdkClass } from '../completion/types';
import type { JavaSnippet } from '../editor/javaSnippets';
import type { JavaJrExtension } from './types';

export class ExtensionRegistry {
  private readonly extensions = new Map<string, JavaJrExtension>();
  private changes = 0;

  /** Increases whenever an extension is added or removed, so caches know to refresh. */
  get version(): number {
    return this.changes;
  }

  /** Returns a function that removes the extension again. */
  register(extension: JavaJrExtension): () => void {
    if (this.extensions.has(extension.id)) {
      throw new Error(`Extension already registered: ${extension.id}`);
    }
    this.extensions.set(extension.id, extension);
    this.changes++;
    return () => {
      if (this.extensions.delete(extension.id)) this.changes++;
    };
  }

  list(): JavaJrExtension[] {
    return [...this.extensions.values()];
  }

  snippets(): JavaSnippet[] {
    return this.list().flatMap((e) => e.contributes.snippets ?? []);
  }

  completionClasses(): JdkClass[] {
    return this.list().flatMap((e) => e.contributes.completionClasses ?? []);
  }

  commands(): Command[] {
    return this.list().flatMap((e) => e.contributes.commands ?? []);
  }
}

export const extensionRegistry = new ExtensionRegistry();