import type { ClassCatalog } from './catalog';

const COMMENTS_AND_TEXT =
  /\/\/[^\n]*|\/\*[\s\S]*?\*\/|"""[\s\S]*?"""|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'/g;
const DECLARATION = /\b(?:class|interface|enum|record)\s+([A-Z][A-Za-z0-9_$]*)/g;
const CAPITALISED_WORD = /\b[A-Z][A-Za-z0-9_$]*\b/g;

/** Replaces comments and text literals by spaces (line breaks stay), so only real code is left. */
export function stripNonCode(source: string): string {
  return source.replace(COMMENTS_AND_TEXT, (match) => match.replace(/[^\n]/g, ' '));
}

/** True for the Scanner in java.util.Scanner: a name written with its package needs no import. */
function followsDot(code: string, start: number): boolean {
  let i = start - 1;
  while (i >= 0 && /\s/.test(code[i])) i--;
  return i >= 0 && code[i] === '.';
}

/**
 * The library classes the code uses (as in "new Scanner(...)" or "List<String> x") but that are not
 * written with a package, not declared in the code itself, and not part of java.lang.
 * Returns their qualified names, sorted. A name the cursor is touching is left out: it may still be
 * being typed. Whether an import already exists is decided later, by importBlockFor.
 */
export function findMissingImports(source: string, catalog: ClassCatalog, cursorOffset?: number): string[] {
  const code = stripNonCode(source);
  const declared = new Set([...code.matchAll(DECLARATION)].map((match) => match[1]));

  const needed = new Map<string, string>();
  for (const match of code.matchAll(CAPITALISED_WORD)) {
    const name = match[0];
    const start = match.index ?? 0;
    const end = start + name.length;
    if (needed.has(name) || declared.has(name)) continue;

    const cls = catalog.find(name);
    if (!cls || cls.hidden || !cls.pkg || cls.pkg === 'java.lang') continue;
    if (followsDot(code, start)) continue;
    if (cursorOffset !== undefined && cursorOffset >= start && cursorOffset <= end) continue;

    needed.set(name, `${cls.pkg}.${name}`);
  }
  return [...needed.values()].sort();
}