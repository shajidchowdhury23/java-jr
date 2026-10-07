import * as monaco from 'monaco-editor';
import { JAVA_SNIPPETS } from './javaSnippets';

/** Registers the snippets with Monaco so they appear in the suggestion list. */
export function registerJavaSnippets(): monaco.IDisposable {
  return monaco.languages.registerCompletionItemProvider('java', {
    provideCompletionItems(model, position) {
      const word = model.getWordUntilPosition(position);
      const range = {
        startLineNumber: position.lineNumber,
        endLineNumber: position.lineNumber,
        startColumn: word.startColumn,
        endColumn: word.endColumn,
      };

      return {
        suggestions: JAVA_SNIPPETS.flatMap((snippet) =>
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