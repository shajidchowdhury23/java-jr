import type { Command } from '../commands/commandRegistry';
import type { JdkClass } from '../completion/types';
import type { JavaSnippet } from '../editor/javaSnippets';

/**
 * A Java Jr extension. This is NOT a VS Code extension: desktop VS Code extensions cannot run in a
 * browser. Java Jr extensions are small bundles of data and commands that the app understands.
 */
export interface JavaJrExtension {
  id: string;
  name: string;
  description: string;
  contributes: {
    commands?: Command[];
    snippets?: JavaSnippet[];
    /** Library classes offered by the autocomplete (language features). */
    completionClasses?: JdkClass[];
  };
}