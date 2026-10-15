import { describe, expect, it } from 'vitest';
import { ClassCatalog } from './catalog';
import { JDK_CLASSES } from './jdkData';
import { declaredTypeOf, membersFor, resolveReceiver } from './resolve';

const catalog = new ClassCatalog(JDK_CLASSES);

function resolve(source: string, expression: string) {
  return resolveReceiver(catalog, source, source.length, expression);
}

describe('declaredTypeOf', () => {
  it('reads local variables', () => {
    const source = 'List<String> names = new ArrayList<>();\nnames.';
    expect(declaredTypeOf(source, 'names', source.length)).toEqual({
      name: 'List',
      args: [{ name: 'String', args: [] }],
    });
  });

  it('infers var from the initializer', () => {
    const source = 'var items = new ArrayList<String>();';
    expect(declaredTypeOf(source, 'items', source.length)?.name).toBe('ArrayList');
    expect(declaredTypeOf('var text = "hi";', 'text', 100)?.name).toBe('String');
  });

  it('reads parameters and for-each variables', () => {
    const parameter = 'static void f(Map<String, Integer> scores) { scores.';
    expect(declaredTypeOf(parameter, 'scores', parameter.length)?.name).toBe('Map');

    const loop = 'for (Map.Entry<String, Integer> e : scores.entrySet()) { e.';
    const entry = declaredTypeOf(loop, 'e', loop.length);
    expect(entry?.name).toBe('Map.Entry');
    expect(entry?.args.map((a) => a.name)).toEqual(['String', 'Integer']);
  });

  it('uses the nearest declaration above the cursor', () => {
    const source = 'void a() { String x = "a"; }\nvoid b() { List<String> x = null; x.';
    expect(declaredTypeOf(source, 'x', source.indexOf('}'))?.name).toBe('String');
    expect(declaredTypeOf(source, 'x', source.length)?.name).toBe('List');
  });

  it('does not mistake keywords for types', () => {
    expect(declaredTypeOf('return count;', 'count', 50)).toBeNull();
  });

  it('returns null for unknown names', () => {
    expect(declaredTypeOf('int a = 1;', 'missing', 10)).toBeNull();
  });
});

describe('resolveReceiver', () => {
  const lists = 'List<String> names = new ArrayList<>();\n';

  it('resolves variables and keeps their generic arguments', () => {
    expect(resolve(lists, 'names')?.type.name).toBe('List');
    expect(resolve(lists, 'names.get(0)')).toEqual({ type: { name: 'String', args: [] }, isStatic: false });
  });

  it('follows stream chains', () => {
    const result = resolve(lists, 'names.stream().filter(x -> true)');
    expect(result?.type.name).toBe('Stream');
    expect(result?.type.args[0].name).toBe('String');
  });

  it('resolves static members and fields', () => {
    expect(resolve('', 'Math')).toEqual({ type: { name: 'Math', args: [] }, isStatic: true });
    expect(resolve('', 'System.out')?.type.name).toBe('PrintStream');
  });

  it('resolves text literals and arrays', () => {
    expect(resolve('', '"abc".trim()')?.type.name).toBe('String');
    const split = resolve('String text = "a,b";\n', 'text.split(",")');
    expect(split?.type.name).toBe('Array');
    expect(resolve('String[] args = null;\n', 'args[0]')?.type.name).toBe('String');
  });

  it('resolves map entries to key and value types', () => {
    const source = 'Map<String, Integer> scores = new HashMap<>();\n';
    const entrySet = resolve(source, 'scores.entrySet()');
    expect(entrySet?.type.name).toBe('Set');
    expect(entrySet?.type.args[0].name).toBe('Map.Entry');
    expect(entrySet?.type.args[0].args.map((a) => a.name)).toEqual(['String', 'Integer']);
  });

  it('returns null when it cannot tell', () => {
    expect(resolve('', 'mystery')).toBeNull();
    expect(resolve(lists, 'names.noSuchMethod()')).toBeNull();
    expect(resolve(lists, 'names.get(0).nothing()')).toBeNull();
  });
});

describe('membersFor', () => {
  const instance = (name: string) => membersFor(catalog, { type: { name, args: [] }, isStatic: false });

  it('lists instance methods plus the methods every object has', () => {
    const names = instance('String')?.methods.map((m) => m.name) ?? [];
    expect(names).toContain('length');
    expect(names).toContain('hashCode');
  });

  it('lists static members of a class name', () => {
    const members = membersFor(catalog, { type: { name: 'Math', args: [] }, isStatic: true });
    expect(members?.methods.map((m) => m.name)).toContain('sqrt');
    expect(members?.fields.map((f) => f.name)).toContain('PI');
  });

  it('gives aliases the members of the class they behave like', () => {
    expect(instance('ArrayList')?.methods.map((m) => m.name)).toContain('size');
    expect(instance('HashMap')?.methods.map((m) => m.name)).toContain('put');
  });

  it('knows nothing about unknown classes', () => {
    expect(instance('MyOwnClass')).toBeNull();
  });
});