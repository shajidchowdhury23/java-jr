export interface ImportEdit {
  /** 1-based line to insert at (the text goes at the start of that line). */
  line: number;
  text: string;
}

interface ImportScan {
  existing: Set<string>;
  lastImport: number;
  packageLine: number;
}

function scanImports(source: string): ImportScan {
  const existing = new Set<string>();
  let lastImport = -1;
  let packageLine = -1;
  source
    .split('\n')
    .map((line) => line.trim())
    .forEach((line, index) => {
      if (line.startsWith('import ')) {
        existing.add(line);
        lastImport = index;
      } else if (/^package\s/.test(line)) {
        packageLine = index;
      }
    });
  return { existing, lastImport, packageLine };
}

/**
 * One edit that adds every import in qualifiedNames that is not in the code yet (an exact import or a
 * wildcard for the same package counts as present). The new imports are sorted. Null when none is needed.
 */
export function importBlockFor(source: string, qualifiedNames: string[]): ImportEdit | null {
  const { existing, lastImport, packageLine } = scanImports(source);
  const statements = [...new Set(qualifiedNames)]
    .filter((qualified) => {
      const pkg = qualified.slice(0, qualified.lastIndexOf('.'));
      return !existing.has(`import ${qualified};`) && !existing.has(`import ${pkg}.*;`);
    })
    .sort()
    .map((qualified) => `import ${qualified};`);
  if (statements.length === 0) return null;

  const block = `${statements.join('\n')}\n`;
  if (lastImport >= 0) return { line: lastImport + 2, text: block };
  if (packageLine >= 0) return { line: packageLine + 2, text: `\n${block}` };
  return { line: 1, text: `${block}\n` };
}

/**
 * Prepares import suggestions for one source file. The returned function gives the edit that adds
 * `import <qualifiedName>;`, or null if that import (or a wildcard for its package) already exists.
 */
export function createImportPlanner(source: string): (qualifiedName: string) => ImportEdit | null {
  return (qualifiedName) => importBlockFor(source, [qualifiedName]);
}

export function importEditFor(source: string, qualifiedName: string): ImportEdit | null {
  return importBlockFor(source, [qualifiedName]);
}