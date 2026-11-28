import { describe, expect, it } from 'vitest';
import { ClassCatalog } from './catalog';
import { importBlockFor } from './imports';
import { JDK_CLASSES } from './jdkData';
import { findMissingImports, stripNonCode } from './missingImports';

const catalog = new ClassCatalog(JDK_CLASSES);
const missing = (source: string, cursor?: number) => findMissingImports(source, catalog, cursor);

describe('findMissingImports', () => {
  it('finds Scanner', () => {
    expect(missing('Scanner sc = new Scanner(System.in);')).toEqual(['java.util.Scanner']);
  });

  it('finds several classes, sorted, each once', () => {
    const source = 'List<String> a = new ArrayList<>(); Map<String, Integer> m = new HashMap<>(); List<String> b;';
    expect(missing(source)).toEqual(['java.util.ArrayList', 'java.util.HashMap', 'java.util.List', 'java.util.Map']);
  });

  it('ignores java.lang classes', () => {
    expect(missing('String s = "x"; Math.abs(1); Integer.parseInt("2"); Thread.sleep(1);')).toEqual([]);
  });

  it('ignores names in comments and text', () => {
    expect(missing('// Scanner here\n/* List */ String s = "new HashMap<>()"; char c = \'S\';')).toEqual([]);
    expect(missing('String t = """\n  Scanner\n  """;')).toEqual([]);
  });

  it('ignores names written with their package', () => {
    expect(missing('java.util.Scanner sc = new java.util.Scanner(System.in);')).toEqual([]);
  });

  it('ignores classes the code declares itself', () => {
    expect(missing('class Stack {} class Main { Stack s = new Stack(); }')).toEqual([]);
    expect(missing('record Date(int d) {} Date x;')).toEqual([]);
  });

  it('skips the name under the cursor, but counts it once the cursor has moved', () => {
    const source = 'Scanner';
    expect(missing(source, source.length)).toEqual([]);
    expect(missing(source)).toEqual(['java.util.Scanner']);
    expect(missing('Scanner sc; Scanner', 'Scanner sc; Scanner'.length)).toEqual(['java.util.Scanner']);
  });

  it('imports the outer class for Map.Entry', () => {
    expect(missing('for (Map.Entry<String, Integer> e : m.entrySet()) {}')).toEqual(['java.util.Map']);
  });

  it('knows classes from other packages', () => {
    expect(
      missing('BufferedReader r; LocalDate d; AtomicInteger n; Pattern p; BigDecimal b; Function<Integer, Integer> f;'),
    ).toEqual([
      'java.io.BufferedReader',
      'java.math.BigDecimal',
      'java.time.LocalDate',
      'java.util.concurrent.atomic.AtomicInteger',
      'java.util.function.Function',
      'java.util.regex.Pattern',
    ]);
  });

  it('ignores names it does not know and the import lines themselves', () => {
    expect(missing('import java.util.Scanner;\nMyClass c;')).toEqual([]);
  });

  it('has no duplicate class names', () => {
    const names = JDK_CLASSES.map((c) => c.name);
    expect(new Set(names).size).toBe(names.length);
  });
});

describe('importBlockFor with missing imports', () => {
  const needed = (source: string) => importBlockFor(source, missing(source));

  it('adds nothing when the import exists, exactly or as a wildcard', () => {
    expect(needed('import java.util.Scanner;\nScanner s;')).toBeNull();
    expect(needed('import java.util.*;\nScanner s; List<String> l;')).toBeNull();
  });

  it('adds only the imports that are missing, after the last import', () => {
    const source = 'import java.util.List;\n\npublic class Main { List<String> a; Scanner s; Map<String,String> m; }';
    expect(needed(source)).toEqual({ line: 2, text: 'import java.util.Map;\nimport java.util.Scanner;\n' });
  });

  it('puts imports after the package line when there are none', () => {
    expect(needed('package app;\n\nclass A { Scanner s; }')).toEqual({
      line: 2,
      text: '\nimport java.util.Scanner;\n',
    });
  });

  it('puts imports at the top of a file with neither', () => {
    expect(needed('class A { Scanner s; }')).toEqual({ line: 1, text: 'import java.util.Scanner;\n\n' });
  });
});

describe('stripNonCode', () => {
  it('keeps line numbers and positions', () => {
    const source = 'a // x\n"b" c';
    expect(stripNonCode(source)).toHaveLength(source.length);
    expect(stripNonCode(source).split('\n')).toHaveLength(2);
  });
});