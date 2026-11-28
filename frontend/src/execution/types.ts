export type ExecutionStatus =
  | 'QUEUED'
  | 'COMPILING'
  | 'COMPILED'
  | 'RUNNING'
  | 'COMPLETED'
  | 'COMPILATION_ERROR'
  | 'RUNTIME_ERROR'
  | 'TIMEOUT'
  | 'MEMORY_LIMIT'
  | 'OUTPUT_LIMIT'
  | 'CANCELLED'
  | 'SANDBOX_ERROR'
  | 'SYSTEM_ERROR';

/** What the UI can show: nothing running (IDLE) or one of the backend states. */
export type UiStatus = 'IDLE' | ExecutionStatus;

export type EventType = 'STATUS' | 'STDOUT' | 'STDERR' | 'STDIN' | 'COMPILE_OUTPUT' | 'SYSTEM';

export interface ExecutionEvent {
  seq: number;
  type: EventType;
  text?: string;
  status?: ExecutionStatus;
}

const NON_TERMINAL = new Set<UiStatus>(['IDLE', 'QUEUED', 'COMPILING', 'COMPILED', 'RUNNING']);

export function isTerminalStatus(status: UiStatus): boolean {
  return !NON_TERMINAL.has(status);
}