const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? '';

export interface HealthResponse {
  status: string;
  service: string;
  javaVersion: string;
  timestamp: string;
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

export const api = {
  health: () => request<HealthResponse>('/health', { signal: AbortSignal.timeout(5000) }),
};