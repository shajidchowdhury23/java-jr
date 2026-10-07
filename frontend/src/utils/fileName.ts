export const DEFAULT_FILE_NAME = 'Main.java';

const PUBLIC_TYPE =
  /\bpublic\s+(?:(?:final|abstract|sealed|non-sealed|strictfp)\s+)*(?:class|interface|enum|record)\s+([A-Za-z_$][A-Za-z0-9_$]*)/;

function stripComments(source: string): string {
  return source.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/\/\/.*$/gm, ' ');
}

/** Derives the .java file name from the public type, falling back to Main.java. */
export function deriveFileName(source: string): string {
  const match = PUBLIC_TYPE.exec(stripComments(source));
  return match ? `${match[1]}.java` : DEFAULT_FILE_NAME;
}