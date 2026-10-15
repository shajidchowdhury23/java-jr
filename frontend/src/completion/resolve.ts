import type { ClassCatalog } from './catalog';
import { OBJECT_METHODS } from './jdkData';
import { splitChain } from './receiver';
import { parseTypeRef, substitute, type TypeRef } from './typeRef';
import type { JdkClass, JdkField, JdkMember } from './types';

const NOT_TYPES = new Set(['return', 'new', 'throw', 'else', 'case', 'import', 'package', 'instanceof', 'assert', 'yield']);

function inferFromInitializer(rest: string): TypeRef | null {
  const creation = /^\s*new\s+([A-Za-z_$][\w$.]*(?:\s*<[^()]*>)?)\s*([(\[])/.exec(rest);
  if (creation) {
    const base = parseTypeRef(creation[1]);
    return base && creation[2] === '[' ? { name: 'Array', args: [base] } : base;
  }
  if (/^\s*"/.test(rest)) return { name: 'String', args: [] };
  return null;
}

/**
 * The declared type of a variable, found by reading the code: locals, parameters, for-each variables.
 * Uses the nearest declaration above the cursor, so the same name in another method is not confused.
 */
export function declaredTypeOf(source: string, name: string, beforeOffset: number): TypeRef | null {
  const escaped = name.replace(/\$/g, '\\$');
  const pattern = new RegExp(
    String.raw`([A-Za-z_$][\w$.]*(?:\s*<[^;(){}=]*>)?(?:\s*\[\s*\])*(?:\s*\.\.\.)?)\s+${escaped}\b\s*(=|;|,|\)|:|\[)`,
    'g',
  );

  const candidates = [...source.matchAll(pattern)].filter((m) => {
    const firstWord = m[1].split(/[\s<[.]/)[0];
    return !NOT_TYPES.has(firstWord);
  });
  if (candidates.length === 0) return null;

  const above = candidates.filter((m) => (m.index ?? 0) < beforeOffset);
  const chosen = above.length > 0 ? above[above.length - 1] : candidates[0];

  const typeText = chosen[1].trim();
  if (typeText !== 'var') return parseTypeRef(typeText);
  if (chosen[2] !== '=') return null;
  return inferFromInitializer(source.slice((chosen.index ?? 0) + chosen[0].length));
}

export interface ResolvedReceiver {
  type: TypeRef;
  /** True for a class name such as Math or Integer, where static members are wanted. */
  isStatic: boolean;
}

function bindingsFor(catalog: ClassCatalog, type: TypeRef): Map<string, TypeRef> {
  const bindings = new Map<string, TypeRef>();
  const cls = catalog.resolve(type.name);
  cls?.typeParams?.forEach((param, index) => {
    if (type.args[index]) bindings.set(param, type.args[index]);
  });
  return bindings;
}

function applyIndexes(type: TypeRef, count: number): TypeRef | null {
  let current: TypeRef | undefined = type;
  for (let i = 0; i < count; i++) {
    if (!current || current.name !== 'Array') return null;
    current = current.args[0];
  }
  return current ?? null;
}

function findMethod(cls: JdkClass, isStatic: boolean, name: string): JdkMember | undefined {
  const methods = isStatic ? cls.statics ?? [] : [...(cls.methods ?? []), ...OBJECT_METHODS];
  return methods.find((m) => m.name === name);
}

function findField(cls: JdkClass, isStatic: boolean, name: string): JdkField | undefined {
  return (isStatic ? cls.staticFields ?? [] : cls.fields ?? []).find((f) => f.name === name);
}

/** The type produced by one step of a chain, e.g. names.stream() on List<String> gives Stream<String>. */
function stepType(
  catalog: ClassCatalog,
  current: TypeRef,
  isStatic: boolean,
  name: string,
  call: boolean,
): TypeRef | null {
  const cls = catalog.resolve(current.name);
  if (!cls) return null;
  const bindings = bindingsFor(catalog, current);

  const typeText = call ? findMethod(cls, isStatic, name)?.returns : findField(cls, isStatic, name)?.type;
  if (!typeText) return null;
  const parsed = parseTypeRef(typeText);
  return parsed ? substitute(parsed, bindings) : null;
}

/** Works out the type of an expression like names.get(0) or System.out, or null if it cannot tell. */
export function resolveReceiver(
  catalog: ClassCatalog,
  source: string,
  offset: number,
  expression: string,
): ResolvedReceiver | null {
  const chain = splitChain(expression);
  if (!chain) return null;

  let current: TypeRef;
  let isStatic = false;
  let steps = chain.segments;

  if (chain.stringLiteral) {
    current = { name: 'String', args: [] };
  } else {
    const [first, ...rest] = steps;
    if (!first || first.call) return null;

    const declared = declaredTypeOf(source, first.name, offset);
    if (declared) {
      current = declared;
    } else if (catalog.find(first.name)) {
      current = { name: first.name, args: [] };
      isStatic = true;
    } else {
      return null;
    }

    const indexed = applyIndexes(current, first.indexes);
    if (!indexed) return null;
    if (first.indexes > 0) isStatic = false;
    current = indexed;
    steps = rest;
  }

  for (const step of steps) {
    const next = stepType(catalog, current, isStatic, step.name, step.call);
    if (!next) return null;
    const indexed = applyIndexes(next, step.indexes);
    if (!indexed) return null;
    current = indexed;
    isStatic = false;
  }
  return { type: current, isStatic };
}

export interface Members {
  methods: JdkMember[];
  fields: JdkField[];
}

export function membersFor(catalog: ClassCatalog, receiver: ResolvedReceiver): Members | null {
  const cls = catalog.resolve(receiver.type.name);
  if (!cls) return null;
  if (receiver.isStatic) {
    return { methods: cls.statics ?? [], fields: cls.staticFields ?? [] };
  }
  const own = cls.methods ?? [];
  const inherited = OBJECT_METHODS.filter((o) => !own.some((m) => m.name === o.name && m.params === o.params));
  return { methods: [...own, ...inherited], fields: cls.fields ?? [] };
}