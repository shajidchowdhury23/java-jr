import { Bug } from 'lucide-react';

export function DiagnosticsPanel() {
  return (
    <div className="h-full overflow-y-auto p-4 font-mono text-xs leading-relaxed sm:text-sm" role="status">
      <div className="flex items-start gap-2 text-stone-400">
        <Bug className="mt-0.5 h-4 w-4 flex-none text-amber-500" aria-hidden="true" />
        <span>
          No diagnostic report yet. Compiler errors, warnings and potential issues will appear here once Debug is
          available.
        </span>
      </div>
    </div>
  );
}