import { describe, expect, it } from 'vitest';
import { ExtensionRegistry } from './registry';
import type { JavaJrExtension } from './types';

const extension = (id: string, contributes: JavaJrExtension['contributes'] = {}): JavaJrExtension => ({
  id,
  name: id,
  description: 'test',
  contributes,
});

describe('ExtensionRegistry', () => {
  it('combines what every extension contributes', () => {
    const registry = new ExtensionRegistry();
    registry.register(extension('a', { snippets: [{ prefixes: ['x'], title: 'X', body: ['x'] }] }));
    registry.register(
      extension('b', {
        snippets: [{ prefixes: ['y'], title: 'Y', body: ['y'] }],
        commands: [{ id: 'b.run', title: 'B', run: () => {} }],
      }),
    );

    expect(registry.snippets().flatMap((s) => s.prefixes)).toEqual(['x', 'y']);
    expect(registry.commands().map((c) => c.id)).toEqual(['b.run']);
    expect(registry.list()).toHaveLength(2);
  });

  it('rejects a duplicate id', () => {
    const registry = new ExtensionRegistry();
    registry.register(extension('a'));
    expect(() => registry.register(extension('a'))).toThrow('already registered');
  });

  it('removes an extension and changes the version so caches refresh', () => {
    const registry = new ExtensionRegistry();
    const before = registry.version;
    const remove = registry.register(extension('a', { completionClasses: [{ name: 'Foo', pkg: 'x', kind: 'class' }] }));
    const afterAdd = registry.version;
    expect(registry.completionClasses()).toHaveLength(1);

    remove();

    expect(registry.completionClasses()).toHaveLength(0);
    expect(afterAdd).toBeGreaterThan(before);
    expect(registry.version).toBeGreaterThan(afterAdd);
  });
});