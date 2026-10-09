import { useEffect, useState } from 'react';
import { STATUS_INFO, type Tone } from '../execution/statusInfo';
import { useExecutionStore } from '../stores/executionStore';

const DOT: Record<Tone, string> = {
  idle: 'bg-stone-500',
  busy: 'bg-amber-400 animate-pulse',
  running: 'bg-emerald-400 animate-pulse',
  ok: 'bg-emerald-500',
  error: 'bg-rose-500',
  stopped: 'bg-stone-400',
};

const TEXT: Record<Tone, string> = {
  idle: 'text-stone-400',
  busy: 'text-amber-300',
  running: 'text-emerald-300',
  ok: 'text-emerald-300',
  error: 'text-rose-300',
  stopped: 'text-stone-300',
};

const seconds = (ms: number) => `${(ms / 1000).toFixed(2)}s`;

export function ExecutionFooter() {
  const status = useExecutionStore((s) => s.status);
  const runStartedAt = useExecutionStore((s) => s.runStartedAt);
  const finalTimeMs = useExecutionStore((s) => s.finalTimeMs);
  const [now, setNow] = useState(() => performance.now());

  useEffect(() => {
    if (status !== 'RUNNING') return;
    const timer = setInterval(() => setNow(performance.now()), 100);
    return () => clearInterval(timer);
  }, [status]);

  const info = STATUS_INFO[status];
  let timeText = '--';
  if (finalTimeMs !== null) timeText = seconds(finalTimeMs);
  else if (status === 'RUNNING' && runStartedAt !== null) timeText = seconds(now - runStartedAt);

  return (
    <div className="flex items-center justify-between border-t border-stone-800/80 bg-stone-900/80 px-4 py-2 font-mono text-[11px]">
      <span role="status" className={`flex items-center gap-1.5 ${TEXT[info.tone]}`}>
        <span className={`h-2 w-2 rounded-full ${DOT[info.tone]}`} aria-hidden="true" />
        {info.label}
      </span>
      <span className="text-stone-400">Execution Time: {timeText}</span>
    </div>
  );
}