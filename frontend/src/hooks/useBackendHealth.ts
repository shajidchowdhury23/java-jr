import { useEffect, useRef, useState } from 'react';
import { api } from '../services/apiClient';
import { useTerminalStore } from '../stores/terminalStore';

export type BackendState = 'checking' | 'online' | 'offline';

export function useBackendHealth(intervalMs = 15000) {
  const [state, setState] = useState<BackendState>('checking');
  const [javaVersion, setJavaVersion] = useState<string | null>(null);
  const previous = useRef<BackendState>('checking');

  useEffect(() => {
    let cancelled = false;

    async function check() {
      let next: BackendState;
      try {
        const health = await api.health();
        if (cancelled) return;
        setJavaVersion(health.javaVersion);
        next = 'online';
      } catch {
        if (cancelled) return;
        next = 'offline';
      }
      setState(next);
      if (previous.current !== next) {
        previous.current = next;
        useTerminalStore
          .getState()
          .append(
            'system',
            next === 'online'
              ? 'Connected to the Java Jr backend.'
              : 'Backend is unreachable. Editing and history still work.',
          );
      }
    }

    void check();
    const timer = setInterval(check, intervalMs);
    return () => {
      cancelled = true;
      clearInterval(timer);
    };
  }, [intervalMs]);

  return { state, javaVersion };
}