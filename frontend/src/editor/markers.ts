import { CONFIDENCE_LABEL } from '../diagnostics/summary';
import type { Diagnostic, RuntimeError } from '../diagnostics/types';

/** Same numeric values as monaco.MarkerSeverity (kept here so this file needs no Monaco import). */
export const MarkerSeverity = { Hint: 1, Info: 2, Warning: 4, Error: 8 } as const;

export interface MarkerData {
  severity: number;
  message: string;
  source: string;
  code?: string;
  startLineNumber: number;
  startColumn: number;
  endLineNumber: number;
  endColumn: number;
}

/** The small part of a Monaco text model that marker building needs. */
export interface MarkerModel {
  getLineCount(): number;
  getLineMaxColumn(lineNumber: number): number;
  getWordAtPosition(position: { lineNumber: number; column: number }): { startColumn: number; endColumn: number } | null;
}

const SEVERITY: Record<Diagnostic['severity'], number> = {
  ERROR: MarkerSeverity.Error,
  WARNING: MarkerSeverity.Warning,
  POTENTIAL_ISSUE: MarkerSeverity.Info,
  INFO: MarkerSeverity.Hint,
};

/** Underlines the word at the column; at the end of a line it underlines the last character. */
function columnRange(model: MarkerModel, line: number, column: number): { startColumn: number; endColumn: number } {
  const maxColumn = model.getLineMaxColumn(line);
  let start = Math.max(1, Math.min(column, maxColumn));
  if (start >= maxColumn) start = Math.max(1, maxColumn - 1);

  const word = model.getWordAtPosition({ lineNumber: line, column: start });
  let end = word && word.endColumn > start ? word.endColumn : start + 1;
  end = Math.min(end, maxColumn);
  return { startColumn: start, endColumn: end };
}

function messageOf(diagnostic: Diagnostic): string {
  const title =
    diagnostic.severity === 'POTENTIAL_ISSUE'
      ? `Potential issue${diagnostic.confidence ? ` (${CONFIDENCE_LABEL[diagnostic.confidence].toLowerCase()})` : ''}: ${diagnostic.message}`
      : diagnostic.message;
  return [title, diagnostic.detail, diagnostic.explanation].filter(Boolean).join('\n');
}

export function buildMarkers(
  model: MarkerModel,
  diagnostics: Diagnostic[],
  runtimeError: RuntimeError | null,
): MarkerData[] {
  const lineCount = model.getLineCount();
  const markers: MarkerData[] = [];

  for (const diagnostic of diagnostics) {
    if (diagnostic.line < 1 || diagnostic.line > lineCount) continue;
    const { startColumn, endColumn } = columnRange(model, diagnostic.line, diagnostic.column);
    markers.push({
      severity: SEVERITY[diagnostic.severity],
      message: messageOf(diagnostic),
      source: diagnostic.rule ? 'Java Jr' : 'javac',
      code: diagnostic.rule,
      startLineNumber: diagnostic.line,
      startColumn,
      endLineNumber: diagnostic.line,
      endColumn,
    });
  }

  if (runtimeError?.line && runtimeError.line >= 1 && runtimeError.line <= lineCount) {
    const simpleName = runtimeError.exceptionType.slice(runtimeError.exceptionType.lastIndexOf('.') + 1);
    const headline = runtimeError.message ? `${simpleName}: ${runtimeError.message}` : simpleName;
    markers.push({
      severity: MarkerSeverity.Error,
      message: `${headline}\n${runtimeError.explanation}`,
      source: 'Runtime',
      startLineNumber: runtimeError.line,
      startColumn: 1,
      endLineNumber: runtimeError.line,
      endColumn: model.getLineMaxColumn(runtimeError.line),
    });
  }
  return markers;
}