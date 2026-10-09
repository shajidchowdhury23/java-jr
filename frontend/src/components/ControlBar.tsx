import { Bug, Download, FilePlus, Loader2, Play, Save, Sparkles, Square } from 'lucide-react';
import { downloadCurrentSource, loadPreset } from '../app/documentActions';
import { commandRegistry } from '../commands/commandRegistry';
import { PRESETS } from '../editor/presets';
import { runProgram, stopProgram } from '../execution/runner';
import { useEditorStore } from '../stores/editorStore';
import { selectIsActive, useExecutionStore } from '../stores/executionStore';

const soon = (what: string) => `Coming soon: ${what}`;

export function ControlBar() {
  const code = useEditorStore((s) => s.code);
  const active = useExecutionStore(selectIsActive);

  return (
    <div
      className="flex flex-none flex-wrap items-center justify-between gap-3 rounded-2xl border border-stone-200/80 bg-white p-3 shadow-md shadow-stone-900/5 dark:border-stone-800 dark:bg-stone-900"
      role="toolbar"
      aria-label="Editor actions"
    >
      <div className="flex flex-wrap items-center gap-2">
        <span className="mr-1 hidden text-xs font-semibold uppercase tracking-wider text-stone-400 lg:inline-block">
          Examples:
        </span>
        {PRESETS.map((preset) => {
          const selected = code === preset.code;
          return (
            <button
              key={preset.id}
              className={`chip${selected ? ' chip-active' : ''}`}
              aria-pressed={selected}
              onClick={() => void loadPreset(preset)}
            >
              {preset.label}
            </button>
          );
        })}
      </div>

      <div className="flex flex-wrap items-center gap-2">
        <button
          className="btn btn-run"
          disabled={active}
          onClick={() => void runProgram()}
          title="Compile and run (F5)"
        >
          {active ? (
            <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
          ) : (
            <Play className="h-4 w-4 fill-current" aria-hidden="true" />
          )}
          <span>{active ? 'Running…' : 'Run'}</span>
        </button>
        <button
          className="btn btn-danger"
          disabled={!active}
          onClick={() => void stopProgram()}
          title="Stop the running program (Shift+F5)"
        >
          <Square className="h-4 w-4 fill-current" aria-hidden="true" />
          <span>Stop</span>
        </button>
        <button className="btn btn-debug" disabled title={soon('compiler and static-analysis diagnostics')}>
          <Bug className="h-4 w-4" aria-hidden="true" />
          <span>Debug</span>
        </button>
        <button className="btn btn-beautify" disabled title={soon('format your code with a real Java formatter')}>
          <Sparkles className="h-4 w-4" aria-hidden="true" />
          <span>Beautify</span>
        </button>
        <button className="btn btn-download" onClick={downloadCurrentSource} title="Download as a .java file">
          <Download className="h-4 w-4" aria-hidden="true" />
          <span>Download</span>
        </button>

        <span className="mx-1 hidden h-5 w-px bg-stone-200 dark:bg-stone-700 sm:block" />

        <button
          className="btn btn-outline"
          onClick={() => void commandRegistry.execute('file.save')}
          title="Save to history (Ctrl+S)"
        >
          <Save className="h-4 w-4" aria-hidden="true" />
          <span>Save</span>
        </button>
        <button
          className="btn btn-outline"
          onClick={() => void commandRegistry.execute('file.new')}
          title="Start a new program"
        >
          <FilePlus className="h-4 w-4" aria-hidden="true" />
          <span>New</span>
        </button>
      </div>
    </div>
  );
}