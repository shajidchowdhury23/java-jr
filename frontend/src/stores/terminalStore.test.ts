import { beforeEach, describe, expect, it } from 'vitest';
import { formatTerminalLine, useTerminalStore } from './terminalStore';

const store = () => useTerminalStore.getState();
const texts = () => store().lines.map((l) => l.text);

describe('terminal chunks', () => {
  beforeEach(() => store().clear());

  it('turns a newline-terminated chunk into one closed line', () => {
    store().appendChunk('stdout', 'Hello\n');
    expect(texts()).toEqual(['Hello']);
    expect(store().lines[0].open).toBe(false);
  });

  it('joins a line split across chunks', () => {
    store().appendChunk('stdout', 'Hel');
    store().appendChunk('stdout', 'lo\n');
    expect(texts()).toEqual(['Hello']);
  });

  it('splits several lines and leaves the last one open', () => {
    store().appendChunk('stdout', 'a\nb\nc');
    expect(texts()).toEqual(['a', 'b', 'c']);
    expect(store().lines[2].open).toBe(true);
  });

  it('keeps blank lines and normalises Windows line endings', () => {
    store().appendChunk('stdout', 'a\r\n\r\nb\n');
    expect(texts()).toEqual(['a', '', 'b']);
  });

  it('starts a new line when the kind changes', () => {
    store().appendChunk('stdout', 'out');
    store().appendChunk('stderr', 'err\n');
    expect(texts()).toEqual(['out', 'err']);
    expect(store().lines[0].open).toBe(false);
  });

  it('shows shell-style system lines without the system prefix', () => {
    store().append('system', '$ javac Main.java');
    store().append('system', 'Starting sandbox...');
    expect(store().lines.map(formatTerminalLine)).toEqual(['$ javac Main.java', '# Starting sandbox...']);
  });
});