import Editor, { type OnMount } from '@monaco-editor/react';
import { useEffect, useMemo } from 'react';
import { commandRegistry } from '../commands/commandRegistry';
import { useEditorStore } from '../stores/editorStore';
import { useSettingsStore } from '../stores/settingsStore';
import { setEditor } from './editorRef';
import { EDITOR_THEME } from './monacoSetup';

export default function EditorPane() {
  const code = useEditorStore((s) => s.code);
  const setCode = useEditorStore((s) => s.setCode);
  const setCursor = useEditorStore((s) => s.setCursor);
  const fontSize = useSettingsStore((s) => s.fontSize);
  const minimap = useSettingsStore((s) => s.minimap);
  const wordWrap = useSettingsStore((s) => s.wordWrap);

  const options = useMemo(
    () => ({
      automaticLayout: true,
      fontFamily: "'Fira Code', ui-monospace, Consolas, monospace",
      fontLigatures: true,
      fontSize,
      lineNumbersMinChars: 3,
      padding: { top: 16, bottom: 16 },
      minimap: { enabled: minimap },
      wordWrap: wordWrap ? ('on' as const) : ('off' as const),
      tabSize: 4,
      insertSpaces: true,
      lineNumbers: 'on' as const,
      folding: true,
      renderLineHighlight: 'all' as const,
      bracketPairColorization: { enabled: true },
      autoClosingBrackets: 'always' as const,
      autoClosingQuotes: 'always' as const,
      autoIndent: 'full' as const,
      tabCompletion: 'on' as const,
      snippetSuggestions: 'top' as const,
      suggestOnTriggerCharacters: true,
      scrollBeyondLastLine: false,
      smoothScrolling: true,
      ariaLabel: 'Java code editor',
      accessibilitySupport: 'auto' as const,
    }),
    [fontSize, minimap, wordWrap],
  );

  const handleMount: OnMount = (editor) => {
    setEditor(editor);
    editor.onDidChangeCursorPosition((e) => setCursor(e.position.lineNumber, e.position.column));

    // Expose app commands in Monaco's command palette (F1 / Ctrl+Shift+P).
    for (const command of commandRegistry.list()) {
      if (command.id === 'palette.open') continue;
      editor.addAction({
        id: `javajr.${command.id}`,
        label: command.title,
        run: () => {
          void commandRegistry.execute(command.id);
        },
      });
    }
    editor.focus();
  };

  useEffect(() => () => setEditor(null), []);

  return (
    <Editor
      height="100%"
      language="java"
      theme={EDITOR_THEME}
      value={code}
      onChange={(value) => setCode(value ?? '')}
      onMount={handleMount}
      options={options}
      loading={<div className="p-4 text-sm text-stone-400">Loading editor…</div>}
    />
  );
}