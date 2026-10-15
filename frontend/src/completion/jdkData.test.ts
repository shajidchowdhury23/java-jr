import { describe, expect, it } from 'vitest';
import { JDK_CLASSES, OBJECT_METHODS } from './jdkData';
import { parseTypeRef } from './typeRef';

describe('JDK data', () => {
  it('has unique class names', () => {
    const names = JDK_CLASSES.map((c) => c.name);
    expect(new Set(names).size).toBe(names.length);
  });

  it('points every alias at an existing class, and aliases carry no members of their own', () => {
    const names = new Set(JDK_CLASSES.map((c) => c.name));
    for (const cls of JDK_CLASSES.filter((c) => c.aliasOf)) {
      expect(names.has(cls.aliasOf as string), cls.name).toBe(true);
      expect(cls.methods ?? []).toEqual([]);
    }
  });

  it('gives every member documentation and a type that parses', () => {
    const members = [
      ...OBJECT_METHODS,
      ...JDK_CLASSES.flatMap((c) => [...(c.methods ?? []), ...(c.statics ?? [])]),
    ];
    for (const method of members) {
      expect(method.doc, method.name).not.toBe('');
      expect(parseTypeRef(method.returns), `${method.name} returns ${method.returns}`).not.toBeNull();
    }
    const fields = JDK_CLASSES.flatMap((c) => [...(c.fields ?? []), ...(c.staticFields ?? [])]);
    for (const field of fields) {
      expect(parseTypeRef(field.type), `${field.name}: ${field.type}`).not.toBeNull();
    }
  });

  it('does not repeat the same method signature within a class', () => {
    for (const cls of JDK_CLASSES) {
      for (const list of [cls.methods ?? [], cls.statics ?? []]) {
        const keys = list.map((m) => `${m.name}(${m.params})`);
        expect(new Set(keys).size, cls.name).toBe(keys.length);
      }
    }
  });

  it('includes the essentials', () => {
    const names = JDK_CLASSES.map((c) => c.name);
    expect(names).toEqual(expect.arrayContaining(['String', 'List', 'ArrayList', 'Map', 'Math', 'Scanner', 'Stream']));
  });
});