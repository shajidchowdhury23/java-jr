import { create } from 'zustand';
import { DEFAULT_SOURCE } from '../editor/defaultSource';
import { isBuiltInSource } from '../editor/presets';
import type { HistoryEntry } from '../history/types';
import { loadDraft } from './draft';

export interface EditorState {
  code: string;
  /** The code as last stored in history (only meaningful when docId is set). */
  savedCode: string;
  docId: string | null;
  docName: string | null;
  cursor: { line: number; column: number };
  setCode: (code: string) => void;
  setCursor: (line: number, column: number) => void;
  loadEntry: (entry: HistoryEntry) => void;
  markSaved: (entry: HistoryEntry) => void;
  setDocName: (name: string) => void;
  detachDocument: () => void;
  /** Starts a new, unsaved program (defaults to the Hello World example). */
  resetDocument: (code?: string) => void;
}

const draft = loadDraft();

export const useEditorStore = create<EditorState>()((set) => ({
  code: draft?.code ?? DEFAULT_SOURCE,
  savedCode: draft?.savedCode ?? '',
  docId: draft?.docId ?? null,
  docName: draft?.docName ?? null,
  cursor: { line: 1, column: 1 },
  setCode: (code) => set({ code }),
  setCursor: (line, column) => set({ cursor: { line, column } }),
  loadEntry: (entry) =>
    set({ code: entry.code, savedCode: entry.code, docId: entry.id, docName: entry.name }),
  markSaved: (entry) => set({ docId: entry.id, docName: entry.name, savedCode: entry.code }),
  setDocName: (docName) => set({ docName }),
  /** Keeps the code in the editor but disconnects it from a (deleted) history entry. */
  detachDocument: () => set({ docId: null, docName: null, savedCode: '' }),
  resetDocument: (code = DEFAULT_SOURCE) => set({ code, savedCode: '', docId: null, docName: null }),
}));

export function hasUnsavedWork(state: Pick<EditorState, 'code' | 'savedCode' | 'docId'>): boolean {
  if (state.docId === null) {
    return state.code.trim() !== '' && !isBuiltInSource(state.code);
  }
  return state.code !== state.savedCode;
}

export function selectSaveLabel(state: EditorState): string {
  if (state.docId === null) return 'Not saved';
  return state.code !== state.savedCode ? 'Unsaved changes' : 'Saved';
}