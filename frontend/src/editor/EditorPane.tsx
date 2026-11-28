import Editor, { type OnMount } from '@monaco-editor/react';
import { useEffect, useMemo, useState } from 'react';
import { commandRegistry } from '../commands/commandRegistry';
import { useDiagnosticsStore } from '../stores/diagnosticsStore';
import { useEditorStore } from '../stores/editorStore';
import { useSettingsStore } from '../stores/settingsStore';
import { getEditor, getMonaco, setEditor } from './editorRef';
import { buildMarkers } from './markers';
import { EDITOR_THEME } from './monacoSetup';
import { startAutoImports } from './autoImports';
import { useTouchDevice } from '../hooks/useTouchDevice';

export default function EditorPane() {
  const code = useEditorStore((s) => s.code);
  const setCode = useEditorStore((s) => s.setCode);
  const setCursor = useEditorStore((s) => s.setCursor);
  const chosenFontSize = useSettingsStore((s) => s.fontSize);
  const touchDevice = useTouchDevice();
  // Phones and tablets always use 14 px; the size chosen in Settings is for computers.
  const fontSize = touchDevice ? 14 : chosenFontSize;
  const wordWrap = useSettingsStore((s) => s.wordWrap);
  const diagnostics = useDiagnosticsStore((s) => s.diagnostics);
  const runtimeError = useDiagnosticsStore((s) => s.runtimeError);
  const analyzedCode = useDiagnosticsStore((s) => s.analyzedCode);
  const [ready, setReady] = useState(false);

  const options = useMemo(
    () => ({
      automaticLayout: true,
      fontFamily: "'Fira Code', ui-monospace, Consolas, monospace",
      fontLigatures: false,
      fontSize,
      lineNumbersMinChars: 3,
      padding: { top: 16, bottom: 16 },
      minimap: { enabled: false },
      overviewRulerLanes: 0,
      overviewRulerBorder: false,
      hideCursorInOverviewRuler: true,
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
      scrollBeyondLastLine: true,
      // The suggestion list should open below the cursor: keep room below it, measure against the window,
      // and keep the list short (Monaco puts it above only when it does not fit below).
      fixedOverflowWidgets: true,
      cursorSurroundingLines: 14,
      cursorSurroundingLinesStyle: 'all' as const,
      suggestFontSize: 13,
      suggestLineHeight: 22,
      suggest: { showStatusBar: false },
      smoothScrolling: true,
      ariaLabel: 'Java code editor',
      accessibilitySupport: 'auto' as const,
    }),
    [fontSize, wordWrap],
  );

  const handleMount: OnMount = (editor, monaco) => {
    setEditor(editor, monaco);
    editor.onDidDispose(startAutoImports(editor));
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
    setReady(true);
  };

  useEffect(() => () => setEditor(null), []);

  // Draw (or clear) the wavy underlines. After an edit the results are stale and their line numbers
  // may have moved, so the underlines are removed until Debug or Run is used again.
  useEffect(() => {
    const instance = getEditor();
    const monaco = getMonaco();
    const model = instance?.getModel();
    if (!instance || !monaco || !model) return;

    const stale = analyzedCode === null || analyzedCode !== code;
    const markers = stale ? [] : buildMarkers(model, diagnostics, runtimeError);
    monaco.editor.setModelMarkers(model, 'javajr', markers);
  }, [ready, diagnostics, runtimeError, analyzedCode, code]);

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