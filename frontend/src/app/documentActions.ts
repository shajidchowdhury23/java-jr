import type { Preset } from '../editor/presets';
import { historyService } from '../history/historyInstance';
import type { HistoryEntry } from '../history/types';
import { confirmDialog, promptDialog } from '../stores/dialogStore';
import { hasUnsavedWork, useEditorStore } from '../stores/editorStore';
import { useUiStore } from '../stores/uiStore';
import { deriveFileName } from '../utils/fileName';
import { messageOf } from '../utils/format';
import { getEditor } from '../editor/editorRef';
import { api, ApiRequestError } from '../services/apiClient';
import { useTerminalStore } from '../stores/terminalStore';

const ui = () => useUiStore.getState();
const editor = () => useEditorStore.getState();

function reportError(prefix: string, error: unknown): void {
  ui().flash(`${prefix}: ${messageOf(error)}`);
}

async function confirmDiscard(): Promise<boolean> {
  if (!hasUnsavedWork(editor())) return true;
  return confirmDialog({
    title: 'Discard unsaved changes?',
    message: 'The code in the editor has changes that are not saved to history. Continuing will discard them.',
    confirmLabel: 'Discard changes',
    danger: true,
  });
}

export async function saveCurrentDocument(): Promise<void> {
  const { code, docId, docName } = editor();
  if (code.trim() === '') {
    ui().flash('Nothing to save: the editor is empty.');
    return;
  }
  try {
    const entry = await historyService.save({ id: docId, code, name: docName ?? undefined });
    editor().markSaved(entry);
    ui().bumpHistory();
    ui().flash(`Saved ${entry.name} in this browser`);
  } catch (error) {
    reportError('Could not save', error);
  }
}

export async function newDocument(): Promise<void> {
  if (!(await confirmDiscard())) return;
  editor().resetDocument();
  ui().flash('Started a new program');
}

export async function loadPreset(preset: Preset): Promise<void> {
  if (editor().docId === null && editor().code === preset.code) return;
  if (!(await confirmDiscard())) return;
  editor().resetDocument(preset.code);
  ui().flash(`Loaded the ${preset.label} example`);
}

export function downloadCurrentSource(): void {
  const { code } = editor();
  if (code.trim() === '') {
    ui().flash('Nothing to download: the editor is empty.');
    return;
  }
  const fileName = deriveFileName(code);
  const url = URL.createObjectURL(new Blob([code], { type: 'text/x-java-source;charset=utf-8' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
  ui().flash(`Downloaded ${fileName}`);
}

export async function openHistoryEntry(entry: HistoryEntry): Promise<void> {
  if (!(await confirmDiscard())) return;
  editor().loadEntry(entry);
  ui().closeDrawer();
  ui().flash(`Opened ${entry.name}`);
}

export async function renameHistoryEntry(entry: HistoryEntry): Promise<void> {
  const name = await promptDialog({ title: 'Rename program', defaultValue: entry.name, confirmLabel: 'Rename' });
  if (!name) return;
  try {
    const updated = await historyService.rename(entry.id, name);
    if (editor().docId === entry.id) editor().setDocName(updated.name);
    ui().bumpHistory();
  } catch (error) {
    reportError('Could not rename', error);
  }
}

export async function duplicateHistoryEntry(entry: HistoryEntry): Promise<void> {
  try {
    const copy = await historyService.duplicate(entry.id);
    ui().bumpHistory();
    ui().flash(`Created ${copy.name}`);
  } catch (error) {
    reportError('Could not duplicate', error);
  }
}

export async function deleteHistoryEntry(entry: HistoryEntry): Promise<void> {
  const confirmed = await confirmDialog({
    title: `Delete ${entry.name}?`,
    message:
      'This permanently removes the saved program and its older versions from this browser. If it is open, the editor keeps the code but it will no longer be saved to history.',
    confirmLabel: 'Delete',
    danger: true,
  });
  if (!confirmed) return;
  try {
    await historyService.remove(entry.id);
    if (editor().docId === entry.id) editor().detachDocument();
    ui().bumpHistory();
    ui().flash(`Deleted ${entry.name}`);
  } catch (error) {
    reportError('Could not delete', error);
  }
}

export async function restoreHistoryRevision(entry: HistoryEntry, index: number): Promise<void> {
  if (!(await confirmDiscard())) return;
  try {
    const restored = await historyService.restoreRevision(entry.id, index);
    editor().loadEntry(restored);
    ui().bumpHistory();
    ui().closeDrawer();
    ui().flash(`Restored an earlier version of ${restored.name}`);
  } catch (error) {
    reportError('Could not restore', error);
  }
}



let formatting = false;

function replaceEditorText(text: string): void {
  const instance = getEditor();
  const model = instance?.getModel();
  if (!instance || !model) {
    editor().setCode(text);
    return;
  }
  // One undo step, so Ctrl+Z brings the old code back; the cursor stays where it was.
  const position = instance.getPosition();
  instance.pushUndoStop();
  instance.executeEdits('beautify', [{ range: model.getFullModelRange(), text }]);
  instance.pushUndoStop();
  if (position) instance.setPosition(position);
}

export async function beautifyCurrentCode(): Promise<void> {
  if (formatting) return;
  const before = editor().code;
  if (before.trim() === '') {
    ui().flash('Nothing to format: the editor is empty.');
    return;
  }

  formatting = true;
  try {
    const result = await api.format(before);
    if (editor().code !== before) {
      ui().flash('The code changed while formatting. Press Beautify again.');
      return;
    }
    if (!result.changed) {
      ui().flash('Your code is already formatted');
      return;
    }
    replaceEditorText(result.formatted);
    ui().flash('Code formatted');
  } catch (error) {
    const message =
      error instanceof ApiRequestError ? error.message : 'Cannot reach the Java Jr backend. Is it running?';
    useTerminalStore.getState().append('stderr', message);
    ui().setPanelTab('terminal');
    ui().flash('Could not format the code');
  } finally {
    formatting = false;
  }
}