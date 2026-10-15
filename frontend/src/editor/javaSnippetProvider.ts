import * as monaco from 'monaco-editor';
import { extensionRegistry } from '../extensions/registry';

/** Offers the snippets contributed by extensions (not after a dot, where methods are wanted). */
export function registerJavaSnippets(): monaco.IDisposable {
  return monaco.languages.registerCompletionItemProvider('java', {
    provideCompletionItems(model, position) {
      const word = model.getWordUntilPosition(position);
      const before = model.getLineContent(position.lineNumber).slice(0, word.startColumn - 1);
      if (before.endsWith('.')) {
        return { suggestions: [] };
      }

      const range = {
        startLineNumber: position.lineNumber,
        endLineNumber: position.lineNumber,
        startColumn: word.startColumn,
        endColumn: word.endColumn,
      };

      return {
        suggestions: extensionRegistry.snippets().flatMap((snippet) =>
          snippet.prefixes.map((prefix) => ({
            label: prefix,
            detail: snippet.title,
            documentation: { value: '```java\n' + snippet.body.join('\n') + '\n```' },
            kind: monaco.languages.CompletionItemKind.Snippet,
            insertText: snippet.body.join('\n'),
            insertTextRules: monaco.languages.CompletionItemInsertTextRule.InsertAsSnippet,
            range,
          })),
        ),
      };
    },
  });
}