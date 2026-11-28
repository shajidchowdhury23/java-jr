import type { editor } from 'monaco-editor';
import { currentCatalog } from '../completion/currentCatalog';
import { importBlockFor } from '../completion/imports';
import { findMissingImports } from '../completion/missingImports';
import { useSettingsStore } from '../stores/settingsStore';
import { useUiStore } from '../stores/uiStore';
import { getEditor } from './editorRef';

export interface ApplyOptions {
  /** Leave out a class name the cursor is touching (it may still be being typed). */
  respectCursor?: boolean;
  /** Ignore the "add imports automatically" setting (used by the explicit command). */
  force?: boolean;
}

/** Adds the imports the code needs, as one undo step. Returns how many were added. */
export function applyMissingImports(options: ApplyOptions = {}): number {
  if (!options.force && !useSettingsStore.getState().autoImports) return 0;
  const instance = getEditor();
  const model = instance?.getModel();
  if (!instance || !model) return 0;

  const source = model.getValue();
  const position = instance.getPosition();
  const cursorOffset = options.respectCursor && position ? model.getOffsetAt(position) : undefined;
  const edit = importBlockFor(source, findMissingImports(source, currentCatalog(), cursorOffset));
  if (!edit) return 0;

  const lineCount = model.getLineCount();
  const atEnd = edit.line > lineCount;
  const line = atEnd ? lineCount : edit.line;
  const column = atEnd ? model.getLineMaxColumn(lineCount) : 1;

  instance.pushUndoStop();
  instance.executeEdits('auto-import', [
    {
      range: { startLineNumber: line, startColumn: column, endLineNumber: line, endColumn: column },
      text: atEnd ? `\n${edit.text}` : edit.text,
      forceMoveMarkers: true,
    },
  ]);
  instance.pushUndoStop();

  const added = edit.text
    .split('\n')
    .filter((text) => text.startsWith('import '))
    .map((text) => text.slice(7, -1));
  useUiStore.getState().flash(added.length === 1 ? `Added import ${added[0]}` : `Added ${added.length} imports`);
  return added.length;
}

/**
 * Watches an editor and adds missing imports shortly after the person stops typing. After an undo or
 * redo it waits for the next real edit, so Ctrl+Z on an import is respected. Returns a stop function.
 */
export function startAutoImports(instance: editor.IStandaloneCodeEditor): () => void {
  let timer: ReturnType<typeof setTimeout> | undefined;
  let paused = false;

  const schedule = () => {
    clearTimeout(timer);
    if (paused) return;
    timer = setTimeout(() => {
      if (instance.hasTextFocus()) applyMissingImports({ respectCursor: true });
    }, 600);
  };

  const content = instance.onDidChangeModelContent((event) => {
    if (event.isUndoing || event.isRedoing) {
      paused = true;
      clearTimeout(timer);
      return;
    }
    paused = false;
    schedule();
  });
  // Moving the cursor off a half-typed name makes that name eligible.
  const cursor = instance.onDidChangeCursorPosition(schedule);

  return () => {
    clearTimeout(timer);
    content.dispose();
    cursor.dispose();
  };
}