const STANDARD_INPUT = /\bSystem\s*\.\s*in\b/;

function withoutComments(source: string): string {
  return source.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/\/\/.*$/gm, ' ');
}

/**
 * True when the program mentions System.in. The backend uses the same rule to give such a program a
 * keyboard (and a longer time limit), so the page can show the input box at the right moment.
 */
export function readsStandardInput(source: string): boolean {
  return STANDARD_INPUT.test(withoutComments(source));
}