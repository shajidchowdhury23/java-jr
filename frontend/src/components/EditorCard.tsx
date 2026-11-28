import { FileCode } from 'lucide-react';
import { lazy, Suspense, useDeferredValue, useMemo } from 'react';
import { selectSaveLabel, useEditorStore } from '../stores/editorStore';
import { deriveFileName } from '../utils/fileName';
import { KeyboardBar } from './KeyboardBar';

// Monaco is heavy: load it after the app shell is on screen.
const EditorPane = lazy(() => import('../editor/EditorPane'));

const SAVE_CLASS: Record<string, string> = {
  Saved: 'text-emerald-400',
  'Unsaved changes': 'text-amber-400',
  'Not saved': 'text-stone-400',
};

export function EditorCard() {
  const code = useEditorStore((s) => s.code);
  const docName = useEditorStore((s) => s.docName);
  const cursor = useEditorStore((s) => s.cursor);
  const saveLabel = useEditorStore(selectSaveLabel);

  const deferredCode = useDeferredValue(code);
  const fileName = useMemo(() => deriveFileName(deferredCode), [deferredCode]);
  const lineCount = useMemo(() => deferredCode.split('\n').length, [deferredCode]);

  return (
    <section
      aria-label="Code editor"
      className="flex h-[55vh] min-h-[340px] flex-col overflow-hidden rounded-2xl border border-stone-800 bg-stone-900 shadow-xl shadow-stone-900/10 desktop:h-auto"
    >
      <div className="flex items-center justify-between gap-3 border-b border-stone-800 bg-stone-950 px-4 py-3">
        <div className="flex min-w-0 items-center gap-3">
          <div className="flex items-center gap-1.5" aria-hidden="true">
            <span className="inline-block h-3 w-3 rounded-full bg-rose-500" />
            <span className="inline-block h-3 w-3 rounded-full bg-amber-500" />
            <span className="inline-block h-3 w-3 rounded-full bg-emerald-500" />
          </div>
          <span className="flex min-w-0 items-center gap-1.5 font-mono text-xs font-medium text-stone-300">
            <FileCode className="h-3.5 w-3.5 flex-none text-java-200" aria-hidden="true" />
            <span className="truncate">{fileName}</span>
            {docName && docName !== fileName && (
              <span className="hidden truncate text-stone-500 md:inline">· {docName}</span>
            )}
          </span>
        </div>

        <div className="flex flex-none items-center gap-3 font-mono text-[11px] text-stone-400">
          <span className={`hidden sm:inline ${SAVE_CLASS[saveLabel] ?? ''}`}>● {saveLabel}</span>
          <span>
            Ln {cursor.line}, Col {cursor.column}
          </span>
          <span className="hidden md:inline">Lines: {lineCount}</span>
        </div>
      </div>

      <div className="min-h-0 flex-1">
        <Suspense fallback={<div className="p-4 text-sm text-stone-400">Loading editor…</div>}>
          <EditorPane />
        </Suspense>
      </div>
      <KeyboardBar />
    </section>
  );
}