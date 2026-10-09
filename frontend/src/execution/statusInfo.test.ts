import { describe, expect, it } from 'vitest';
import { STATUS_INFO } from './statusInfo';
import { isTerminalStatus, type UiStatus } from './types';

describe('execution statuses', () => {
  it('has a label for every status', () => {
    for (const info of Object.values(STATUS_INFO)) {
      expect(info.label).not.toBe('');
    }
  });

  it('classifies terminal and non-terminal statuses like the backend', () => {
    const running: UiStatus[] = ['IDLE', 'QUEUED', 'COMPILING', 'COMPILED', 'RUNNING'];
    const finished: UiStatus[] = [
      'COMPLETED',
      'COMPILATION_ERROR',
      'RUNTIME_ERROR',
      'TIMEOUT',
      'MEMORY_LIMIT',
      'OUTPUT_LIMIT',
      'CANCELLED',
      'SANDBOX_ERROR',
      'SYSTEM_ERROR',
    ];
    running.forEach((s) => expect(isTerminalStatus(s)).toBe(false));
    finished.forEach((s) => expect(isTerminalStatus(s)).toBe(true));
  });
});