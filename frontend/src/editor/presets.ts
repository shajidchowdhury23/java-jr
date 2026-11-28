import { DEFAULT_SOURCE } from './defaultSource';

/** True when the code is the starting program (nothing of the person's would be lost by replacing it). */
export function isBuiltInSource(code: string): boolean {
  return code === DEFAULT_SOURCE;
}