import { describe, expect, it, vi } from 'vitest';
import { CommandRegistry, matchesShortcut } from './commandRegistry';

const event = (over: Partial<Parameters<typeof matchesShortcut>[0]>) => ({
  key: 's',
  ctrlKey: false,
  metaKey: false,
  shiftKey: false,
  altKey: false,
  ...over,
});

describe('matchesShortcut', () => {
  it('matches Ctrl+S and Cmd+S', () => {
    expect(matchesShortcut(event({ ctrlKey: true }), 'Ctrl+S')).toBe(true);
    expect(matchesShortcut(event({ metaKey: true }), 'Ctrl+S')).toBe(true);
  });

  it('rejects a missing or extra modifier', () => {
    expect(matchesShortcut(event({}), 'Ctrl+S')).toBe(false);
    expect(matchesShortcut(event({ ctrlKey: true, shiftKey: true }), 'Ctrl+S')).toBe(false);
  });

  it('matches shifted letters and punctuation', () => {
    expect(matchesShortcut(event({ key: 'P', ctrlKey: true, shiftKey: true }), 'Ctrl+Shift+P')).toBe(true);
    expect(matchesShortcut(event({ key: ',', ctrlKey: true }), 'Ctrl+,')).toBe(true);
  });
});

describe('CommandRegistry', () => {
  it('registers, executes and unregisters', async () => {
    const registry = new CommandRegistry();
    const run = vi.fn();
    const unregister = registry.register({ id: 'a', title: 'A', shortcut: 'Ctrl+A', run });

    await registry.execute('a');
    expect(run).toHaveBeenCalledOnce();
    expect(registry.findByShortcut(event({ key: 'a', ctrlKey: true }))?.id).toBe('a');

    unregister();
    await expect(registry.execute('a')).rejects.toThrow('Unknown command');
  });

  it('rejects duplicate ids and shortcuts', () => {
    const registry = new CommandRegistry();
    registry.register({ id: 'a', title: 'A', shortcut: 'Ctrl+A', run: () => {} });
    expect(() => registry.register({ id: 'a', title: 'A2', run: () => {} })).toThrow();
    expect(() => registry.register({ id: 'b', title: 'B', shortcut: 'ctrl+a', run: () => {} })).toThrow();
  });
});