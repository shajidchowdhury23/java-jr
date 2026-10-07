import { describe, expect, it } from 'vitest';
import { JAVA_SNIPPETS } from './javaSnippets';

describe('JAVA_SNIPPETS', () => {
  it('has unique prefixes', () => {
    const all = JAVA_SNIPPETS.flatMap((s) => s.prefixes);
    expect(new Set(all).size).toBe(all.length);
  });

  it('has a title and a body for every snippet', () => {
    for (const snippet of JAVA_SNIPPETS) {
      expect(snippet.prefixes.length).toBeGreaterThan(0);
      expect(snippet.title).not.toBe('');
      expect(snippet.body.length).toBeGreaterThan(0);
    }
  });

  it('includes the essentials', () => {
    const all = JAVA_SNIPPETS.flatMap((s) => s.prefixes);
    expect(all).toEqual(expect.arrayContaining(['sout', 'main', 'fori', 'foreach']));
  });

  it('keeps braces balanced', () => {
    for (const snippet of JAVA_SNIPPETS) {
      const text = snippet.body.join('\n').replace(/\$\{\d+:[^}]*\}/g, '');
      expect(text.split('{').length).toBe(text.split('}').length);
    }
  });
});