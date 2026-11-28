import { describe, expect, it } from 'vitest';
import { readsStandardInput } from './inputDetection';

describe('readsStandardInput', () => {
  it('detects Scanner and reader programs', () => {
    expect(readsStandardInput('Scanner sc = new Scanner(System.in);')).toBe(true);
    expect(readsStandardInput('new BufferedReader(new InputStreamReader(System . in))')).toBe(true);
  });

  it('ignores programs that only print', () => {
    expect(readsStandardInput('System.out.println("hi");')).toBe(false);
    expect(readsStandardInput('System.err.println(1); int input = 2;')).toBe(false);
  });

  it('ignores mentions in comments', () => {
    expect(readsStandardInput('// reads System.in later\nint x = 1;')).toBe(false);
    expect(readsStandardInput('/* System.in */ int x = 1;')).toBe(false);
  });
});