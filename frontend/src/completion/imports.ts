export interface ImportEdit {
    /** 1-based line to insert at (the text goes at the start of that line). */
    line: number;
    text: string;
  }
  
  /**
   * Prepares import suggestions for one source file. The returned function gives the edit that adds
   * `import <qualifiedName>;`, or null if that import (or a wildcard for its package) already exists.
   */
  export function createImportPlanner(source: string): (qualifiedName: string) => ImportEdit | null {
    const lines = source.split('\n').map((line) => line.trim());
    const existing = new Set<string>();
    let lastImport = -1;
    let packageLine = -1;
  
    lines.forEach((line, index) => {
      if (line.startsWith('import ')) {
        existing.add(line);
        lastImport = index;
      } else if (/^package\s/.test(line)) {
        packageLine = index;
      }
    });
  
    return (qualifiedName) => {
      const pkg = qualifiedName.slice(0, qualifiedName.lastIndexOf('.'));
      const statement = `import ${qualifiedName};`;
      if (existing.has(statement) || existing.has(`import ${pkg}.*;`)) return null;
  
      if (lastImport >= 0) return { line: lastImport + 2, text: `${statement}\n` };
      if (packageLine >= 0) return { line: packageLine + 2, text: `\n${statement}\n` };
      return { line: 1, text: `${statement}\n\n` };
    };
  }
  
  export function importEditFor(source: string, qualifiedName: string): ImportEdit | null {
    return createImportPlanner(source)(qualifiedName);
  }