import { create } from 'zustand';

export type LineKind = 'stdout' | 'stderr' | 'system' | 'compile-error' | 'runtime-exception';

export interface TerminalLine {
  id: number;
  kind: LineKind;
  text: string;
}

// Prefixes keep line types distinguishable without relying on colour alone.
export const LINE_PREFIX: Record<LineKind, string> = {
  stdout: '',
  stderr: '! ',
  system: '# ',
  'compile-error': 'error: ',
  'runtime-exception': 'exception: ',
};

export function formatTerminalLine(line: TerminalLine): string {
  return LINE_PREFIX[line.kind] + line.text;
}

const MAX_LINES = 5000;
let nextId = 1;

interface TerminalState {
  lines: TerminalLine[];
  autoScroll: boolean;
  append: (kind: LineKind, text: string) => void;
  clear: () => void;
  toggleAutoScroll: () => void;
}

export const useTerminalStore = create<TerminalState>()((set) => ({
  lines: [
    {
      id: nextId++,
      kind: 'system',
      text: 'Ready. Run, Stop, Debug and Beautify are coming soon. Editing, saving, history and download already work.',
    },
  ],
  autoScroll: true,
  append: (kind, text) =>
    set((s) => ({ lines: [...s.lines, { id: nextId++, kind, text }].slice(-MAX_LINES) })),
  clear: () => set({ lines: [] }),
  toggleAutoScroll: () => set((s) => ({ autoScroll: !s.autoScroll })),
}));