import { loader } from '@monaco-editor/react';
import * as monaco from 'monaco-editor';
import editorWorker from 'monaco-editor/esm/vs/editor/editor.worker?worker';
import { registerJavaSnippets } from './javaSnippetProvider';
import { registerJdkCompletions } from '../completion/provider';

// Java only needs the base editor worker (tokenization is built in).
self.MonacoEnvironment = {
  getWorker: () => new editorWorker(),
};

// Use the bundled Monaco instead of downloading it from a CDN.
loader.config({ monaco });

export const EDITOR_THEME = 'javajr-dark';

// Warm stone background and green accents, matching the Java Jr design.
monaco.editor.defineTheme(EDITOR_THEME, {
  base: 'vs-dark',
  inherit: true,
  rules: [
    { token: 'keyword', foreground: '95d5b2' },
    { token: 'string', foreground: 'fcd34d' },
    { token: 'number', foreground: 'fda4af' },
    { token: 'comment', foreground: '78716c', fontStyle: 'italic' },
    { token: 'type.identifier', foreground: '7dd3fc' },
    { token: 'annotation', foreground: 'fdba74' },
  ],
  colors: {
    'editor.background': '#1c1917',
    'editor.foreground': '#f5f5f4',
    'editorGutter.background': '#0c0a09',
    'editorLineNumber.foreground': '#57534e',
    'editorLineNumber.activeForeground': '#a8a29e',
    'editor.lineHighlightBackground': '#292524',
    'editor.selectionBackground': '#2d6a4f88',
    'editorCursor.foreground': '#b7e4c7',
    'minimap.background': '#1c1917',
  },
});

registerJavaSnippets();
registerJdkCompletions();