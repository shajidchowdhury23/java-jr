import type { Monaco } from '@monaco-editor/react';
import type { editor } from 'monaco-editor';

let currentEditor: editor.IStandaloneCodeEditor | null = null;
let currentMonaco: Monaco | null = null;

export function setEditor(instance: editor.IStandaloneCodeEditor | null, monaco: Monaco | null = null): void {
  currentEditor = instance;
  currentMonaco = instance ? monaco : null;
}

export function getEditor(): editor.IStandaloneCodeEditor | null {
  return currentEditor;
}

export function getMonaco(): Monaco | null {
  return currentMonaco;
}

/** Scrolls the editor to a position and puts the cursor there (used by "click a problem to jump"). */
export function revealPosition(line: number, column = 1): void {
  const instance = currentEditor;
  if (!instance) return;
  instance.revealLineInCenter(line);
  instance.setPosition({ lineNumber: line, column });
  instance.focus();
}