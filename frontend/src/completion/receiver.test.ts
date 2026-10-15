import { describe, expect, it } from 'vitest';
import { receiverExpression, splitChain } from './receiver';

describe('receiverExpression', () => {
  it('finds names, calls and member chains', () => {
    expect(receiverExpression('    names')).toBe('names');
    expect(receiverExpression('System.out')).toBe('System.out');
    expect(receiverExpression('foo(a, b).bar')).toBe('foo(a, b).bar');
    expect(receiverExpression('x = list.stream()')).toBe('list.stream()');
  });

  it('finds text literals and index expressions', () => {
    expect(receiverExpression('"abc"')).toBe('"abc"');
    expect(receiverExpression('int y = args[0]')).toBe('args[0]');
  });

  it('follows a chain continued on the next line', () => {
    const text = 'names.stream()\n        .filter(x -> x > 1)';
    expect(receiverExpression(text)).toBe(text);
  });

  it('returns null when there is nothing before the dot', () => {
    expect(receiverExpression('')).toBeNull();
    expect(receiverExpression('int x = 5; ')).toBeNull();
    expect(receiverExpression('foo(')).toBeNull();
  });
});

describe('splitChain', () => {
  it('splits calls, fields and indexes', () => {
    expect(splitChain('list.stream().filter(x -> x > 1)')).toEqual({
      stringLiteral: false,
      segments: [
        { name: 'list', call: false, indexes: 0 },
        { name: 'stream', call: true, indexes: 0 },
        { name: 'filter', call: true, indexes: 0 },
      ],
    });
    expect(splitChain('args[0].length')?.segments[0]).toEqual({ name: 'args', call: false, indexes: 1 });
  });

  it('handles a text literal as the start', () => {
    expect(splitChain('"abc".trim()')).toEqual({
      stringLiteral: true,
      segments: [{ name: 'trim', call: true, indexes: 0 }],
    });
    expect(splitChain('"abc"')).toEqual({ stringLiteral: true, segments: [] });
  });

  it('ignores brackets inside text literals', () => {
    const chain = splitChain('names.get("a)b")');
    expect(chain?.segments.map((s) => s.name)).toEqual(['names', 'get']);
  });

  it('returns null for things that are not a plain chain', () => {
    expect(splitChain('')).toBeNull();
    expect(splitChain('foo(')).toBeNull();
    expect(splitChain('a + b')).toBeNull();
  });
});