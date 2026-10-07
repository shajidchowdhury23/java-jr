import { useEffect, useRef } from 'react';
import { formatTerminalLine, useTerminalStore, type LineKind } from '../stores/terminalStore';

const LINE_CLASS: Record<LineKind, string> = {
  stdout: 'text-emerald-400',
  stderr: 'text-rose-400',
  system: 'text-stone-400',
  'compile-error': 'text-rose-400',
  'runtime-exception': 'text-rose-400',
};

export function TerminalPanel() {
  const lines = useTerminalStore((s) => s.lines);
  const autoScroll = useTerminalStore((s) => s.autoScroll);
  const boxRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const box = boxRef.current;
    if (autoScroll && box) box.scrollTop = box.scrollHeight;
  }, [lines, autoScroll]);

  return (
    <div
      ref={boxRef}
      role="log"
      aria-label="Terminal output"
      tabIndex={0}
      className="h-full space-y-1 overflow-y-auto p-4 font-mono text-xs leading-relaxed sm:text-sm"
    >
      {lines.length === 0 ? (
        <div className="text-stone-400">{'// Terminal cleared.'}</div>
      ) : (
        lines.map((line) => (
          <div key={line.id} className={`whitespace-pre-wrap break-words ${LINE_CLASS[line.kind]}`}>
            {formatTerminalLine(line)}
          </div>
        ))
      )}
    </div>
  );
}