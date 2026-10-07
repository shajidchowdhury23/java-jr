import { Copy, ShieldAlert, Terminal, Trash2 } from 'lucide-react';
import type { ReactNode } from 'react';
import { formatTerminalLine, useTerminalStore } from '../stores/terminalStore';
import { useUiStore, type PanelTab } from '../stores/uiStore';
import { DiagnosticsPanel } from './DiagnosticsPanel';
import { TerminalPanel } from './TerminalPanel';

interface TabProps {
  id: PanelTab;
  active: boolean;
  accent: string;
  icon: ReactNode;
  children: ReactNode;
  onSelect: (id: PanelTab) => void;
}

function Tab({ id, active, accent, icon, children, onSelect }: TabProps) {
  return (
    <button
      role="tab"
      aria-selected={active}
      onClick={() => onSelect(id)}
      className={`flex items-center gap-1.5 rounded-lg px-3 py-1 font-mono text-xs font-medium transition-colors ${
        active ? `bg-stone-800 ${accent}` : 'text-stone-400 hover:text-stone-200'
      }`}
    >
      {icon}
      {children}
    </button>
  );
}

export function TerminalCard() {
  const tab = useUiStore((s) => s.panelTab);
  const setTab = useUiStore((s) => s.setPanelTab);
  const flash = useUiStore((s) => s.flash);
  const autoScroll = useTerminalStore((s) => s.autoScroll);
  const clear = useTerminalStore((s) => s.clear);
  const toggleAutoScroll = useTerminalStore((s) => s.toggleAutoScroll);

  async function copyOutput() {
    try {
      const text = useTerminalStore.getState().lines.map(formatTerminalLine).join('\n');
      await navigator.clipboard.writeText(text);
      flash('Terminal output copied');
    } catch {
      flash('Could not copy to the clipboard');
    }
  }

  return (
    <section
      aria-label="Terminal and diagnostics"
      className="flex h-[40vh] min-h-[240px] flex-col overflow-hidden rounded-2xl border border-stone-800 bg-stone-950 shadow-xl shadow-stone-900/10 lg:h-auto"
    >
      <div className="flex items-center justify-between gap-2 border-b border-stone-800 bg-stone-900 px-4 py-3">
        <div className="flex items-center gap-2" role="tablist" aria-label="Output views">
          <Tab
            id="terminal"
            active={tab === 'terminal'}
            accent="text-emerald-400"
            icon={<Terminal className="h-3.5 w-3.5" aria-hidden="true" />}
            onSelect={setTab}
          >
            Output Terminal
          </Tab>
          <Tab
            id="diagnostics"
            active={tab === 'diagnostics'}
            accent="text-amber-400"
            icon={<ShieldAlert className="h-3.5 w-3.5" aria-hidden="true" />}
            onSelect={setTab}
          >
            Diagnostics
          </Tab>
        </div>

        {tab === 'terminal' && (
          <div className="flex items-center gap-2 text-xs text-stone-400">
            <label className="hidden cursor-pointer items-center gap-1.5 font-mono sm:flex">
              <input
                type="checkbox"
                className="accent-java-500"
                checked={autoScroll}
                onChange={toggleAutoScroll}
              />
              Auto-scroll
            </label>
            <button
              onClick={() => void copyOutput()}
              className="rounded p-1 transition-colors hover:bg-stone-800 hover:text-stone-200"
              aria-label="Copy terminal output"
              title="Copy output"
            >
              <Copy className="h-3.5 w-3.5" aria-hidden="true" />
            </button>
            <button
              onClick={clear}
              className="rounded p-1 transition-colors hover:bg-stone-800 hover:text-stone-200"
              aria-label="Clear terminal"
              title="Clear console"
            >
              <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
            </button>
          </div>
        )}
      </div>

      <div className="min-h-0 flex-1" role="tabpanel">
        {tab === 'terminal' ? <TerminalPanel /> : <DiagnosticsPanel />}
      </div>

      <div className="flex items-center justify-between border-t border-stone-800/80 bg-stone-900/80 px-4 py-2 font-mono text-[11px] text-stone-400">
        <span className="flex items-center gap-1.5">
          <span className="h-2 w-2 rounded-full bg-stone-500" aria-hidden="true" />
          Idle
        </span>
        <span>Execution Time: --</span>
      </div>
    </section>
  );
}