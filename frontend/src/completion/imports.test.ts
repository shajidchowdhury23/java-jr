import { describe, expect, it } from 'vitest';
import { importEditFor } from './imports';

describe('importEditFor', () => {
  it('adds the first import above the class', () => {
    expect(importEditFor('public class Main {}', 'java.util.List')).toEqual({
      line: 1,
      text: 'import java.util.List;\n\n',
    });
  });

  it('adds the import after the last existing one', () => {
    const source = 'import java.util.Map;\nimport java.util.Set;\n\npublic class Main {}';
    expect(importEditFor(source, 'java.util.List')).toEqual({ line: 3, text: 'import java.util.List;\n' });
  });

  it('adds the import after the package line when there are no imports', () => {
    const source = 'package demo;\n\npublic class Main {}';
    expect(importEditFor(source, 'java.util.List')).toEqual({ line: 2, text: '\nimport java.util.List;\n' });
  });

  it('does nothing when the import or a wildcard already exists', () => {
    expect(importEditFor('import java.util.List;\nclass A {}', 'java.util.List')).toBeNull();
    expect(importEditFor('import java.util.*;\nclass A {}', 'java.util.List')).toBeNull();
  });

  it('is not fooled by a wildcard for a different package', () => {
    expect(importEditFor('import java.io.*;\nclass A {}', 'java.util.List')).not.toBeNull();
  });
});