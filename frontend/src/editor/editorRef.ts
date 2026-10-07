import type { editor } from 'monaco-editor';

let current: editor.IStandaloneCodeEditor | null = null;

export function setEditor(instance: editor.IStandaloneCodeEditor | null): void {
  current = instance;
}

export function getEditor(): editor.IStandaloneCodeEditor | null {
  return current;
}