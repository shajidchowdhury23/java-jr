import * as monaco from 'monaco-editor';
import { extensionRegistry } from '../extensions/registry';
import { ClassCatalog } from './catalog';
import { createImportPlanner } from './imports';
import { receiverExpression } from './receiver';
import { membersFor, resolveReceiver, type Members } from './resolve';

let cached: { version: number; catalog: ClassCatalog } | null = null;

function currentCatalog(): ClassCatalog {
  if (!cached || cached.version !== extensionRegistry.version) {
    cached = { version: extensionRegistry.version, catalog: new ClassCatalog(extensionRegistry.completionClasses()) };
  }
  return cached.catalog;
}

type Range = monaco.IRange;

function memberItems(members: Members, range: Range): monaco.languages.CompletionItem[] {
  const pad = (index: number) => String(index).padStart(3, '0');
  const items: monaco.languages.CompletionItem[] = [];

  members.fields.forEach((field, index) => {
    items.push({
      label: field.name,
      kind: monaco.languages.CompletionItemKind.Field,
      detail: field.type,
      documentation: field.doc,
      insertText: field.name,
      sortText: `0${pad(index)}`,
      range,
    });
  });

  members.methods.forEach((method, index) => {
    items.push({
      label: { label: method.name, detail: `(${method.params})`, description: method.returns },
      kind: monaco.languages.CompletionItemKind.Method,
      documentation: { value: `**${method.returns}** ${method.name}(${method.params})\n\n${method.doc}` },
      insertText: method.params ? `${method.name}($0)` : `${method.name}()`,
      insertTextRules: monaco.languages.CompletionItemInsertTextRule.InsertAsSnippet,
      sortText: `1${pad(index)}`,
      range,
    });
  });
  return items;
}

function classItems(catalog: ClassCatalog, source: string, range: Range): monaco.languages.CompletionItem[] {
  const planImport = createImportPlanner(source);
  return catalog
    .all()
    .filter((cls) => !cls.hidden)
    .map((cls) => {
      const edit = cls.pkg && cls.pkg !== 'java.lang' ? planImport(`${cls.pkg}.${cls.name}`) : null;
      return {
        label: cls.name,
        kind:
          cls.kind === 'interface'
            ? monaco.languages.CompletionItemKind.Interface
            : monaco.languages.CompletionItemKind.Class,
        detail: cls.pkg,
        documentation: cls.doc,
        insertText: cls.name,
        additionalTextEdits: edit
          ? [{ range: { startLineNumber: edit.line, startColumn: 1, endLineNumber: edit.line, endColumn: 1 }, text: edit.text }]
          : undefined,
        range,
      };
    });
}

/**
 * Suggests methods after a dot (when the type can be worked out from the code) and library class names,
 * adding the missing import when a class is chosen. Everything comes from the extension registry.
 */
export function registerJdkCompletions(): monaco.IDisposable {
  return monaco.languages.registerCompletionItemProvider('java', {
    triggerCharacters: ['.'],
    provideCompletionItems(model, position) {
      const catalog = currentCatalog();
      const word = model.getWordUntilPosition(position);
      const range: Range = {
        startLineNumber: position.lineNumber,
        endLineNumber: position.lineNumber,
        startColumn: word.startColumn,
        endColumn: word.endColumn,
      };

      const source = model.getValue();
      const offset = model.getOffsetAt({ lineNumber: position.lineNumber, column: word.startColumn });
      const before = source.slice(0, offset);

      if (before.endsWith('.')) {
        const expression = receiverExpression(before.slice(0, -1));
        const receiver = expression ? resolveReceiver(catalog, source, offset, expression) : null;
        const members = receiver ? membersFor(catalog, receiver) : null;
        return { suggestions: members ? memberItems(members, range) : [] };
      }
      return { suggestions: classItems(catalog, source, range) };
    },
  });
}