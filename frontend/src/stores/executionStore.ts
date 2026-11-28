import { create } from 'zustand';
import { isTerminalStatus, type UiStatus } from '../execution/types';

export type RunKind = 'run' | 'debug';

interface ExecutionState {
  executionId: string | null;
  mode: RunKind | null;
  status: UiStatus;
  /** The program mentions System.in, so it can be given input while it runs. */
  readsInput: boolean;
  /** performance.now() when the program started running (for the live timer). */
  runStartedAt: number | null;
  /** Authoritative run time reported by the server after the run ends. */
  finalTimeMs: number | null;
  begin: (mode: RunKind, readsInput: boolean) => void;
  reset: () => void;
  setStatus: (status: UiStatus) => void;
  setExecutionId: (id: string) => void;
  markRunStarted: () => void;
  setFinalTime: (id: string, ms: number) => void;
}

export const useExecutionStore = create<ExecutionState>()((set, get) => ({
  executionId: null,
  mode: null,
  status: 'IDLE',
  readsInput: false,
  runStartedAt: null,
  finalTimeMs: null,
  begin: (mode, readsInput) =>
    set({ executionId: null, mode, readsInput, status: 'QUEUED', runStartedAt: null, finalTimeMs: null }),
  reset: () =>
    set({ executionId: null, mode: null, readsInput: false, status: 'IDLE', runStartedAt: null, finalTimeMs: null }),
  setStatus: (status) => set({ status }),
  setExecutionId: (executionId) => set({ executionId }),
  markRunStarted: () => set({ runStartedAt: performance.now() }),
  // Ignored if a newer run has started in the meantime.
  setFinalTime: (id, ms) => {
    if (get().executionId === id) set({ finalTimeMs: ms });
  },
}));

export const selectIsActive = (state: ExecutionState): boolean =>
  state.status !== 'IDLE' && !isTerminalStatus(state.status);