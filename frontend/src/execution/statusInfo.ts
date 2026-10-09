import type { UiStatus } from './types';

export type Tone = 'idle' | 'busy' | 'running' | 'ok' | 'error' | 'stopped';

export interface StatusInfo {
  label: string;
  tone: Tone;
}

/** Text labels for every state, so status never depends on colour alone. */
export const STATUS_INFO: Record<UiStatus, StatusInfo> = {
  IDLE: { label: 'Idle', tone: 'idle' },
  QUEUED: { label: 'Queued', tone: 'busy' },
  COMPILING: { label: 'Compiling…', tone: 'busy' },
  COMPILED: { label: 'Compiled', tone: 'busy' },
  RUNNING: { label: 'Running…', tone: 'running' },
  COMPLETED: { label: 'Completed', tone: 'ok' },
  COMPILATION_ERROR: { label: 'Compilation error', tone: 'error' },
  RUNTIME_ERROR: { label: 'Runtime error', tone: 'error' },
  TIMEOUT: { label: 'Time limit exceeded', tone: 'error' },
  MEMORY_LIMIT: { label: 'Memory limit exceeded', tone: 'error' },
  OUTPUT_LIMIT: { label: 'Output limit exceeded', tone: 'error' },
  CANCELLED: { label: 'Stopped', tone: 'stopped' },
  SANDBOX_ERROR: { label: 'Sandbox unavailable', tone: 'error' },
  SYSTEM_ERROR: { label: 'System error', tone: 'error' },
};