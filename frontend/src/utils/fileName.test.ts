import { describe, expect, it } from 'vitest';
import { deriveFileName } from './fileName';

describe('deriveFileName', () => {
  it('uses the public class name', () => {
    expect(deriveFileName('public class Student {\n}')).toBe('Student.java');
  });

  it('falls back to Main.java without a public type', () => {
    expect(deriveFileName('class Helper {}')).toBe('Main.java');
  });

  it('ignores commented-out declarations', () => {
    const src = '// public class Fake {}\n/* public class Fake2 {} */\npublic class Real {}';
    expect(deriveFileName(src)).toBe('Real.java');
  });

  it('supports modifiers and records', () => {
    expect(deriveFileName('public final class Util {}')).toBe('Util.java');
    expect(deriveFileName('public record Point(int x, int y) {}')).toBe('Point.java');
  });
});