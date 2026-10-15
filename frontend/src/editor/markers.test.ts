import { describe, expect, it } from 'vitest';
import type { Diagnostic } from '../diagnostics/types';
import { buildMarkers, MarkerSeverity, type MarkerModel } from './markers';

/** A fake text model built from plain text, mimicking Monaco's behaviour. */
function modelOf(source: string): MarkerModel {
  const lines = source.split('\n');
  return {
    getLineCount: () => lines.length,
    getLineMaxColumn: (line) => lines[line - 1].length + 1,
    getWordAtPosition: ({ lineNumber, column }) => {
      const regex = /\w+/g;
      let match: RegExpExecArray | null;
      while ((match = regex.exec(lines[lineNumber - 1])) !== null) {
        const start = match.index + 1;
        const end = start + match[0].length;
        if (column >= start && column <= end) return { startColumn: start, endColumn: end };
      }
      return null;
    },
  };
}

const base: Diagnostic = { line: 1, column: 1, severity: 'ERROR', message: 'oops' };

describe('buildMarkers', () => {
  it('underlines the whole word and appends the explanation', () => {
    const model = modelOf('int x = 1;\nint y = oops;');
    const [marker] = buildMarkers(
      model,
      [{ ...base, line: 2, column: 9, message: 'cannot find symbol', explanation: 'Check the spelling.' }],
      null,
    );

    expect(marker.severity).toBe(MarkerSeverity.Error);
    expect(marker.startColumn).toBe(9);
    expect(marker.endColumn).toBe(13);
    expect(marker.message).toBe('cannot find symbol\nCheck the spelling.');
    expect(marker.source).toBe('javac');
  });

  it('underlines the last character when the column is past the end of the line', () => {
    const model = modelOf('System.out.println(1)');
    const [marker] = buildMarkers(model, [{ ...base, column: 22, message: "';' expected" }], null);

    expect(marker.startColumn).toBe(21);
    expect(marker.endColumn).toBe(22);
  });

  it('labels potential issues with their confidence and uses the info severity', () => {
    const model = modelOf('for (;;) {}');
    const [marker] = buildMarkers(
      model,
      [{ ...base, severity: 'POTENTIAL_ISSUE', confidence: 'MEDIUM', rule: 'infinite-loop', message: 'This loop never ends' }],
      null,
    );

    expect(marker.severity).toBe(MarkerSeverity.Info);
    expect(marker.message.startsWith('Potential issue (medium confidence): This loop never ends')).toBe(true);
    expect(marker.source).toBe('Java Jr');
    expect(marker.code).toBe('infinite-loop');
  });

  it('maps warnings to the warning severity', () => {
    const [marker] = buildMarkers(modelOf('int a = 1;'), [{ ...base, severity: 'WARNING' }], null);
    expect(marker.severity).toBe(MarkerSeverity.Warning);
  });

  it('skips lines that do not exist', () => {
    expect(buildMarkers(modelOf('one line'), [{ ...base, line: 99 }], null)).toEqual([]);
  });

  it('marks the whole line of a runtime error', () => {
    const model = modelOf('a\nbbbb');
    const [marker] = buildMarkers(model, [], {
      exceptionType: 'java.lang.ArithmeticException',
      message: '/ by zero',
      line: 2,
      stackTrace: 'trace',
      explanation: 'You divided by zero.',
    });

    expect(marker.severity).toBe(MarkerSeverity.Error);
    expect(marker.startColumn).toBe(1);
    expect(marker.endColumn).toBe(5);
    expect(marker.message).toContain('ArithmeticException: / by zero');
    expect(marker.message).toContain('You divided by zero.');
    expect(marker.source).toBe('Runtime');
  });
});