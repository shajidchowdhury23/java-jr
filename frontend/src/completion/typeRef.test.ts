import { describe, expect, it } from 'vitest';
import { parseTypeRef, substitute, type TypeRef } from './typeRef';

const ref = (name: string, ...args: TypeRef[]): TypeRef => ({ name, args });

describe('parseTypeRef', () => {
  it('parses plain and generic types', () => {
    expect(parseTypeRef('String')).toEqual(ref('String'));
    expect(parseTypeRef('List<String>')).toEqual(ref('List', ref('String')));
    expect(parseTypeRef('Map<String, List<Integer>>')).toEqual(
      ref('Map', ref('String'), ref('List', ref('Integer'))),
    );
  });

  it('treats a diamond as no arguments', () => {
    expect(parseTypeRef('ArrayList<>')).toEqual(ref('ArrayList'));
  });

  it('parses arrays and varargs as Array', () => {
    expect(parseTypeRef('int[]')).toEqual(ref('Array', ref('int')));
    expect(parseTypeRef('String[][]')).toEqual(ref('Array', ref('Array', ref('String'))));
    expect(parseTypeRef('String...')).toEqual(ref('Array', ref('String')));
  });

  it('handles wildcards and package prefixes', () => {
    expect(parseTypeRef('? extends Number')).toEqual(ref('Number'));
    expect(parseTypeRef('?')).toEqual(ref('Object'));
    expect(parseTypeRef('java.util.List<String>')).toEqual(ref('List', ref('String')));
    expect(parseTypeRef('Map.Entry<K,V>')).toEqual(ref('Map.Entry', ref('K'), ref('V')));
  });

  it('rejects text that is not a type', () => {
    expect(parseTypeRef('')).toBeNull();
    expect(parseTypeRef('List<')).toBeNull();
    expect(parseTypeRef('a + b')).toBeNull();
  });
});

describe('substitute', () => {
  it('replaces bound type parameters, also inside generics', () => {
    const bindings = new Map<string, TypeRef>([['E', ref('String')]]);
    expect(substitute(ref('Stream', ref('E')), bindings)).toEqual(ref('Stream', ref('String')));
    expect(substitute(ref('E'), bindings)).toEqual(ref('String'));
  });

  it('leaves unbound parameters alone', () => {
    expect(substitute(ref('List', ref('E')), new Map())).toEqual(ref('List', ref('E')));
  });
});