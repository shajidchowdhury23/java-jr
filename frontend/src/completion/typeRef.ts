/** A parsed Java type such as List<String>: a name and its generic arguments. */
export interface TypeRef {
  name: string;
  args: TypeRef[];
}

/** Drops package prefixes: java.util.List becomes List, but Map.Entry stays Map.Entry. */
function simpleName(name: string): string {
  const parts = name.split('.');
  while (parts.length > 1 && /^[a-z]/.test(parts[0])) {
    parts.shift();
  }
  return parts.join('.');
}

function splitTopLevel(text: string): string[] {
  if (text.trim() === '') return [];
  const parts: string[] = [];
  let depth = 0;
  let start = 0;
  for (let i = 0; i < text.length; i++) {
    if (text[i] === '<') depth++;
    else if (text[i] === '>') depth--;
    else if (text[i] === ',' && depth === 0) {
      parts.push(text.slice(start, i));
      start = i + 1;
    }
  }
  parts.push(text.slice(start));
  return parts;
}

function parseBase(text: string): TypeRef | null {
  if (text.startsWith('?')) {
    const bound = /^\?\s+(?:extends|super)\s+(.+)$/.exec(text);
    return bound ? parseTypeRef(bound[1]) : { name: 'Object', args: [] };
  }
  const open = text.indexOf('<');
  if (open === -1) {
    return /^[A-Za-z_$][\w$.]*$/.test(text) ? { name: simpleName(text), args: [] } : null;
  }
  if (!text.endsWith('>')) return null;
  const name = text.slice(0, open).trim();
  if (!/^[A-Za-z_$][\w$.]*$/.test(name)) return null;

  const args: TypeRef[] = [];
  for (const part of splitTopLevel(text.slice(open + 1, -1))) {
    const parsed = parseTypeRef(part);
    if (!parsed) return null;
    args.push(parsed);
  }
  return { name: simpleName(name), args };
}

/** Parses "List<String>", "Map<String, List<Integer>>", "int[]", "String...", "java.util.List<?>". */
export function parseTypeRef(text: string): TypeRef | null {
  let rest = text.trim();
  if (rest === '') return null;

  let arrayDepth = 0;
  while (/\[\s*\]\s*$/.test(rest)) {
    rest = rest.replace(/\[\s*\]\s*$/, '').trim();
    arrayDepth++;
  }
  if (/\.\.\.\s*$/.test(rest)) {
    rest = rest.replace(/\.\.\.\s*$/, '').trim();
    arrayDepth++;
  }

  let ref = parseBase(rest);
  if (!ref) return null;
  for (let i = 0; i < arrayDepth; i++) {
    ref = { name: 'Array', args: [ref] };
  }
  return ref;
}

/** Replaces type parameters (E, K, V...) by their actual types. Unbound ones stay as they are. */
export function substitute(ref: TypeRef, bindings: Map<string, TypeRef>): TypeRef {
  const bound = bindings.get(ref.name);
  if (bound && ref.args.length === 0) return bound;
  return { name: ref.name, args: ref.args.map((arg) => substitute(arg, bindings)) };
}