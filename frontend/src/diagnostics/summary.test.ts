import { describe, expect, it } from 'vitest';
import { describeSummary, summarize } from './summary';
import type { Diagnostic, Severity } from './types';

const diagnostic = (severity: Severity): Diagnostic => ({ line: 1, column: 1, severity, message: 'm' });

describe('summarize', () => {
  it('counts each severity and treats a runtime error as an error', () => {
    const summary = summarize(
      [diagnostic('ERROR'), diagnostic('WARNING'), diagnostic('WARNING'), diagnostic('POTENTIAL_ISSUE')],
      true,
    );

    expect(summary).toEqual({ errors: 2, warnings: 2, potentialIssues: 1, infos: 0, total: 5 });
  });
});

describe('describeSummary', () => {
  it('writes counts with correct plurals', () => {
    const summary = summarize(
      [diagnostic('ERROR'), diagnostic('WARNING'), diagnostic('WARNING'), diagnostic('POTENTIAL_ISSUE')],
      false,
    );

    expect(describeSummary(summary)).toBe('1 error · 2 warnings · 1 potential issue');
  });

  it('says so when nothing was found', () => {
    expect(describeSummary(summarize([], false))).toBe('No problems found');
  });
});