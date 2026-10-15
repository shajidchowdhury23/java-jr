import { Bug, CircleAlert, Lightbulb, TriangleAlert } from 'lucide-react';
import { CONFIDENCE_LABEL, SEVERITY_LABEL, describeSummary, summarize } from '../diagnostics/summary';
import type { Diagnostic, Severity } from '../diagnostics/types';
import { revealPosition } from '../editor/editorRef';
import { useDiagnosticsStore } from '../stores/diagnosticsStore';
import { useEditorStore } from '../stores/editorStore';

const TONE: Record<Severity, string> = {
  ERROR: 'text-rose-300',
  WARNING: 'text-amber-300',
  POTENTIAL_ISSUE: 'text-sky-300',
  INFO: 'text-stone-300',
};

function SeverityIcon({ severity }: { severity: Severity }) {
  const className = `mt-0.5 h-4 w-4 flex-none ${TONE[severity]}`;
  if (severity === 'ERROR') return <CircleAlert className={className} aria-hidden="true" />;
  if (severity === 'WARNING') return <TriangleAlert className={className} aria-hidden="true" />;
  return <Lightbulb className={className} aria-hidden="true" />;
}

function JumpButton({ line, column }: { line: number; column?: number }) {
  return (
    <button
      onClick={() => revealPosition(line, column ?? 1)}
      className="rounded px-1.5 py-0.5 text-[11px] text-stone-300 underline-offset-2 hover:bg-stone-800 hover:underline"
      aria-label={`Go to line ${line}`}
    >
      Line {line}
      {column ? `, Col ${column}` : ''}
    </button>
  );
}

function DiagnosticItem({ diagnostic }: { diagnostic: Diagnostic }) {
  return (
    <li className="flex gap-2 rounded-lg border border-stone-800 bg-stone-900/60 p-2.5">
      <SeverityIcon severity={diagnostic.severity} />
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-x-2 gap-y-1 text-[11px]">
          <span className={`font-bold ${TONE[diagnostic.severity]}`}>{SEVERITY_LABEL[diagnostic.severity]}</span>
          {diagnostic.confidence && <span className="text-stone-400">{CONFIDENCE_LABEL[diagnostic.confidence]}</span>}
          <JumpButton line={diagnostic.line} column={diagnostic.column} />
        </div>
        <p className="mt-1 break-words text-stone-100">{diagnostic.message}</p>
        {diagnostic.detail && (
          <p className="mt-1 whitespace-pre-wrap break-words text-stone-400">{diagnostic.detail}</p>
        )}
        {diagnostic.explanation && (
          <p className="mt-1 break-words font-sans text-stone-300">{diagnostic.explanation}</p>
        )}
      </div>
    </li>
  );
}

export function DiagnosticsPanel() {
  const diagnostics = useDiagnosticsStore((s) => s.diagnostics);
  const runtimeError = useDiagnosticsStore((s) => s.runtimeError);
  const analyzedCode = useDiagnosticsStore((s) => s.analyzedCode);
  const origin = useDiagnosticsStore((s) => s.origin);
  const code = useEditorStore((s) => s.code);

  if (analyzedCode === null) {
    return (
      <div className="h-full overflow-y-auto p-4 font-mono text-xs leading-relaxed sm:text-sm" role="status">
        <div className="flex items-start gap-2 text-stone-400">
          <Bug className="mt-0.5 h-4 w-4 flex-none text-amber-500" aria-hidden="true" />
          <span>
            No diagnostic report yet. Press Debug (F6) to compile your code with all warnings, check it for likely
            mistakes, and run it. Errors from Run also appear here.
          </span>
        </div>
      </div>
    );
  }

  const summary = summarize(diagnostics, runtimeError !== null);
  const stale = analyzedCode !== code;

  return (
    <div className="h-full space-y-3 overflow-y-auto p-4 font-mono text-xs leading-relaxed sm:text-sm">
      <div className="flex flex-wrap items-center justify-between gap-2" role="status">
        <span className="font-semibold text-stone-100">{describeSummary(summary)}</span>
        <span className="text-[11px] text-stone-400">From {origin === 'debug' ? 'Debug' : 'Run'}</span>
      </div>

      {stale && (
        <p className="rounded-lg border border-amber-500/40 bg-amber-500/10 p-2 text-[12px] text-amber-200">
          The code has changed since these results. Press Debug (F6) to refresh them; the underlines in the editor are
          hidden until then.
        </p>
      )}

      {runtimeError && (
        <section aria-label="Runtime error" className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-3">
          <div className="flex flex-wrap items-center gap-2">
            <CircleAlert className="h-4 w-4 flex-none text-rose-300" aria-hidden="true" />
            <h3 className="font-bold text-rose-200">Runtime Error</h3>
            {runtimeError.line && <JumpButton line={runtimeError.line} />}
          </div>
          <p className="mt-2 break-words font-sans text-stone-100">{runtimeError.explanation}</p>
          <p className="mt-2 break-words text-stone-300">
            {runtimeError.exceptionType}
            {runtimeError.message ? `: ${runtimeError.message}` : ''}
          </p>
          <details className="mt-2">
            <summary className="cursor-pointer text-[12px] text-stone-300">Technical details (stack trace)</summary>
            <pre className="mt-2 overflow-x-auto whitespace-pre-wrap break-words rounded bg-stone-950 p-2 text-[11px] text-stone-300">
              {runtimeError.stackTrace}
            </pre>
          </details>
        </section>
      )}

      {diagnostics.length > 0 && (
        <ul className="space-y-2">
          {diagnostics.map((diagnostic, index) => (
            <DiagnosticItem key={`${diagnostic.line}-${diagnostic.column}-${diagnostic.rule ?? 'javac'}-${index}`} diagnostic={diagnostic} />
          ))}
        </ul>
      )}

      {summary.total === 0 && (
        <p className="font-sans text-stone-400">
          Nothing to report. Keep in mind that these checks cannot catch every logic mistake, so keep testing your
          program.
        </p>
      )}
    </div>
  );
}