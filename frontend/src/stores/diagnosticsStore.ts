import { create } from 'zustand';
import type { Diagnostic, RuntimeError } from '../diagnostics/types';

interface DiagnosticsResult {
  diagnostics: Diagnostic[];
  runtimeError: RuntimeError | null;
  /** The exact code these results describe; if the editor differs, the results are stale. */
  analyzedCode: string;
  origin: 'run' | 'debug';
  executionId: string;
}

interface DiagnosticsState {
  diagnostics: Diagnostic[];
  runtimeError: RuntimeError | null;
  analyzedCode: string | null;
  origin: 'run' | 'debug' | null;
  executionId: string | null;
  setResult: (result: DiagnosticsResult) => void;
  clear: () => void;
}

export const useDiagnosticsStore = create<DiagnosticsState>()((set) => ({
  diagnostics: [],
  runtimeError: null,
  analyzedCode: null,
  origin: null,
  executionId: null,
  setResult: (result) => set(result),
  clear: () =>
    set({ diagnostics: [], runtimeError: null, analyzedCode: null, origin: null, executionId: null }),
}));