import type { Diagnostic, RuntimeError } from '../diagnostics/types';
import type { ExecutionStatus } from '../execution/types';

const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? '';

export interface HealthResponse {
  status: string;
  service: string;
  javaVersion: string;
  timestamp: string;
}

export interface ExecutionAccepted {
  executionId: string;
  status: ExecutionStatus;
}

export interface ExecutionResult {
  executionId: string;
  status: ExecutionStatus;
  finished: boolean;
  message?: string;
  exitCode?: number;
  diagnostics: Diagnostic[];
  runtimeError?: RuntimeError;
  compileTimeMs: number;
  runTimeMs: number;
  totalTimeMs: number;
}

export interface FormatResponse {
  formatted: string;
  changed: boolean;
}

export interface DiagnosticsResponse {
  analyzed: boolean;
  note?: string;
  diagnostics: Diagnostic[];
}

export class ApiRequestError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly code?: string,
    readonly requestId?: string,
  ) {
    super(message);
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(`${API_BASE}/api/v1${path}`, {
    ...init,
    headers: { Accept: 'application/json', ...init?.headers },
  });
  if (!response.ok) {
    let body: { message?: string; code?: string; requestId?: string } | undefined;
    try {
      body = await response.json();
    } catch {
      // Non-JSON error body: fall back to the status text.
    }
    throw new ApiRequestError(body?.message ?? response.statusText, response.status, body?.code, body?.requestId);
  }
  return (await response.json()) as T;
}

function postCode<T>(path: string, code: string): Promise<T> {
  return request<T>(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ code }),
  });
}

/** ws:// or wss:// URL for the backend, derived from the API base (or this page when proxied). */
export function buildWebSocketUrl(path: string): string {
  const base = API_BASE || window.location.origin;
  return base.replace(/^http/, 'ws') + path;
}

export const api = {
  health: () => request<HealthResponse>('/health', { signal: AbortSignal.timeout(5000) }),
  execute: (code: string) => postCode<ExecutionAccepted>('/execute', code),
  debug: (code: string) => postCode<ExecutionAccepted>('/debug', code),
  diagnostics: (code: string) => postCode<DiagnosticsResponse>('/diagnostics', code),
  format: (code: string) => postCode<FormatResponse>('/format', code),
  stop: (id: string) => request<ExecutionAccepted>(`/stop/${encodeURIComponent(id)}`, { method: 'POST' }),
  sendInput: (id: string, text: string, endOfInput: boolean) =>
    request<ExecutionAccepted>(`/executions/${encodeURIComponent(id)}/input`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ text, endOfInput }),
    }),
  getExecution: (id: string) => request<ExecutionResult>(`/executions/${encodeURIComponent(id)}`),
};