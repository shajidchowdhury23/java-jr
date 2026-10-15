/** One step of an expression chain: names.get(0)[1] is { name: 'get', call: true, indexes: 0 } then... */
export interface Segment {
  name: string;
  call: boolean;
  /** How many [..] follow, e.g. 1 for args[0]. */
  indexes: number;
}

export interface Chain {
  /** The chain starts with a text literal such as "abc". */
  stringLiteral: boolean;
  segments: Segment[];
}

function endOfString(text: string, start: number): number {
  for (let i = start + 1; i < text.length; i++) {
    if (text[i] === '\\') i++;
    else if (text[i] === '"') return i;
  }
  return -1;
}

function startOfString(text: string, closingQuote: number): number {
  for (let i = closingQuote - 1; i >= 0; i--) {
    if (text[i] === '"' && text[i - 1] !== '\\') return i;
  }
  return -1;
}

/** Index of the bracket that closes the one at `open`, skipping text literals. -1 if unbalanced. */
function matchForward(text: string, open: number, openChar: string, closeChar: string): number {
  let depth = 0;
  for (let i = open; i < text.length; i++) {
    const c = text[i];
    if (c === '"') {
      const end = endOfString(text, i);
      if (end < 0) return -1;
      i = end;
    } else if (c === openChar) depth++;
    else if (c === closeChar && --depth === 0) return i;
  }
  return -1;
}

/** Index of the bracket that opens the one at `close`, scanning backwards. -1 if unbalanced. */
function matchBackward(text: string, close: number): number {
  const closeChar = text[close];
  const openChar = closeChar === ')' ? '(' : '[';
  let depth = 0;
  for (let i = close; i >= 0; i--) {
    const c = text[i];
    if (c === '"') {
      const start = startOfString(text, i);
      if (start < 0) return -1;
      i = start;
    } else if (c === closeChar) depth++;
    else if (c === openChar && --depth === 0) return i;
  }
  return -1;
}

/**
 * The expression just before a dot. Given the text before the dot, walks backwards over
 * identifiers, calls, indexes, text literals and chains continued on a new line.
 */
export function receiverExpression(textBeforeDot: string): string | null {
  const text = textBeforeDot;
  let i = text.length;
  while (i > 0) {
    const c = text[i - 1];
    if (/[\w$.]/.test(c)) {
      i--;
      continue;
    }
    if (c === ')' || c === ']') {
      const open = matchBackward(text, i - 1);
      if (open < 0) return null;
      i = open;
      continue;
    }
    if (c === '"') {
      const start = startOfString(text, i - 1);
      if (start < 0) return null;
      i = start;
      continue;
    }
    if (/\s/.test(c) && text[i] === '.') {
      // A chain continued on the next line: ".filter(...)" under "names.stream()"
      let j = i;
      while (j > 0 && /\s/.test(text[j - 1])) j--;
      if (j > 0 && /[\w$)\]"]/.test(text[j - 1])) {
        i = j;
        continue;
      }
    }
    break;
  }
  const expression = text.slice(i).trim();
  return expression === '' ? null : expression;
}

/** Splits "names.stream().filter(x -> x > 1)" into its steps. Returns null if it is not a plain chain. */
export function splitChain(expression: string): Chain | null {
  const text = expression.trim();
  let i = 0;
  let stringLiteral = false;

  if (text.startsWith('"')) {
    const end = endOfString(text, 0);
    if (end < 0) return null;
    stringLiteral = true;
    i = end + 1;
    while (i < text.length && /\s/.test(text[i])) i++;
    if (i < text.length) {
      if (text[i] !== '.') return null;
      i++;
    }
  }

  const segments: Segment[] = [];
  while (i < text.length) {
    while (i < text.length && /\s/.test(text[i])) i++;
    const identifier = /^[A-Za-z_$][\w$]*/.exec(text.slice(i));
    if (!identifier) return null;
    i += identifier[0].length;

    let call = false;
    let indexes = 0;
    while (i < text.length) {
      if (text[i] === '(' && !call && indexes === 0) {
        const close = matchForward(text, i, '(', ')');
        if (close < 0) return null;
        call = true;
        i = close + 1;
      } else if (text[i] === '[') {
        const close = matchForward(text, i, '[', ']');
        if (close < 0) return null;
        indexes++;
        i = close + 1;
      } else {
        break;
      }
    }
    segments.push({ name: identifier[0], call, indexes });

    while (i < text.length && /\s/.test(text[i])) i++;
    if (i >= text.length) break;
    if (text[i] !== '.') return null;
    i++;
  }

  if (!stringLiteral && segments.length === 0) return null;
  return { stringLiteral, segments };
}