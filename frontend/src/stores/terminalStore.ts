import { create } from 'zustand';

export type LineKind = 'stdout' | 'stderr' | 'system' | 'compile-error' | 'runtime-exception';

export interface TerminalLine {
  id: number;
  kind: LineKind;
  text: string;
  /** True while the line has no terminating newline yet (more text may still arrive). */
  open: boolean;
}

// Prefixes keep line types distinguishable without relying on colour alone.
export const LINE_PREFIX: Record<LineKind, string> = {
  stdout: '',
  stderr: '! ',
  system: '# ',
  'compile-error': '',
  'runtime-exception': 'exception: ',
};

export function formatTerminalLine(line: TerminalLine): string {
  if (line.text === '') return ''; // blank lines stay blank, with no lone "#"
  // Shell-style command lines ("$ javac Main.java") read better without a prefix.
  if (line.kind === 'system' && line.text.startsWith('$ ')) return line.text;
  return LINE_PREFIX[line.kind] + line.text;
}

const MAX_LINES = 5000;
let nextId = 1;

interface TerminalState {
  lines: TerminalLine[];
  autoScroll: boolean;
  /** Adds one finished line (always starts on a new line). */
  append: (kind: LineKind, text: string) => void;
  /** Adds streamed text that may contain several lines or end in the middle of one. */
  appendChunk: (kind: LineKind, chunk: string) => void;
  clear: () => void;
  toggleAutoScroll: () => void;
}

export const useTerminalStore = create<TerminalState>()((set) => ({
  lines: [
    {
      id: nextId++,
      kind: 'system',
      text: 'Ready. Press Run (F5) to compile and run your program. Debug is coming soon.',      
      open: false,
    },
  ],
  autoScroll: true,

  append: (kind, text) =>
    set((s) => {
      const lines = [...s.lines];
      const last = lines[lines.length - 1];
      if (last?.open) lines[lines.length - 1] = { ...last, open: false };
      lines.push({ id: nextId++, kind, text, open: false });
      return { lines: lines.slice(-MAX_LINES) };
    }),

  appendChunk: (kind, chunk) =>
    set((s) => {
      const parts = chunk.replace(/\r\n?/g, '\n').split('\n');
      const lines = [...s.lines];

      parts.forEach((part, index) => {
        const terminated = index < parts.length - 1;
        if (part === '' && !terminated) return; // nothing after the final newline

        const last = lines[lines.length - 1];
        if (index === 0 && last && last.open && last.kind === kind) {
          lines[lines.length - 1] = { ...last, text: last.text + part, open: !terminated };
          return;
        }
        if (last?.open) lines[lines.length - 1] = { ...last, open: false };
        lines.push({ id: nextId++, kind, text: part, open: !terminated });
      });

      return { lines: lines.slice(-MAX_LINES) };
    }),

  clear: () => set({ lines: [] }),
  toggleAutoScroll: () => set((s) => ({ autoScroll: !s.autoScroll })),
}));