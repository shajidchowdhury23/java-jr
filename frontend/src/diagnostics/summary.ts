import type { Confidence, Diagnostic, Severity } from './types';

export const SEVERITY_LABEL: Record<Severity, string> = {
  ERROR: 'Confirmed error',
  WARNING: 'Warning',
  POTENTIAL_ISSUE: 'Potential issue',
  INFO: 'Note',
};

export const CONFIDENCE_LABEL: Record<Confidence, string> = {
  LOW: 'Low confidence',
  MEDIUM: 'Medium confidence',
  HIGH: 'High confidence',
};

export interface Summary {
  errors: number;
  warnings: number;
  potentialIssues: number;
  infos: number;
  total: number;
}

/** A runtime crash counts as an error. */
export function summarize(diagnostics: Diagnostic[], hasRuntimeError: boolean): Summary {
  const count = (severity: Severity) => diagnostics.filter((d) => d.severity === severity).length;
  const errors = count('ERROR') + (hasRuntimeError ? 1 : 0);
  const warnings = count('WARNING');
  const potentialIssues = count('POTENTIAL_ISSUE');
  const infos = count('INFO');
  return { errors, warnings, potentialIssues, infos, total: errors + warnings + potentialIssues + infos };
}

function plural(count: number, singular: string, pluralForm = `${singular}s`): string {
  return `${count} ${count === 1 ? singular : pluralForm}`;
}

export function describeSummary(summary: Summary): string {
  const parts: string[] = [];
  if (summary.errors) parts.push(plural(summary.errors, 'error'));
  if (summary.warnings) parts.push(plural(summary.warnings, 'warning'));
  if (summary.potentialIssues) parts.push(plural(summary.potentialIssues, 'potential issue'));
  if (summary.infos) parts.push(plural(summary.infos, 'note'));
  return parts.length === 0 ? 'No problems found' : parts.join(' · ');
}