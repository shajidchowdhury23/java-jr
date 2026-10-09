import 'fake-indexeddb/auto';
import { describe, expect, it } from 'vitest';
import { HistoryService, MAX_REVISIONS, searchEntries, sortEntries } from './historyService';
import { LocalHistoryRepository } from './LocalHistoryRepository';

let dbCounter = 0;

function makeService() {
  let clock = 1_000;
  let idCounter = 0;
  return new HistoryService(
    new LocalHistoryRepository(`test-db-${dbCounter++}`),
    () => (clock += 10),
    () => `id-${idCounter++}`,
  );
}

describe('HistoryService', () => {
  it('creates an entry named after the public class', async () => {
    const service = makeService();
    const entry = await service.save({ code: 'public class Student {}' });
    expect(entry.name).toBe('Student.java');
    expect(entry.revisions).toEqual([]);
    expect(await service.list()).toHaveLength(1);
  });

  it('updates an entry and keeps the previous code as a revision', async () => {
    const service = makeService();
    const first = await service.save({ code: 'class A {}' });
    const second = await service.save({ id: first.id, code: 'class A { int x; }' });
    expect(second.id).toBe(first.id);
    expect(second.revisions).toHaveLength(1);
    expect(second.revisions[0].code).toBe('class A {}');
  });

  it('does not add a revision when the code is unchanged', async () => {
    const service = makeService();
    const first = await service.save({ code: 'class A {}' });
    const again = await service.save({ id: first.id, code: 'class A {}' });
    expect(again.revisions).toHaveLength(0);
  });

  it('caps revisions', async () => {
    const service = makeService();
    let entry = await service.save({ code: 'v0' });
    for (let i = 1; i <= MAX_REVISIONS + 5; i++) {
      entry = await service.save({ id: entry.id, code: `v${i}` });
    }
    expect(entry.revisions).toHaveLength(MAX_REVISIONS);
  });

  it('renames with trimming and rejects empty names', async () => {
    const service = makeService();
    const entry = await service.save({ code: 'class A {}' });
    expect((await service.rename(entry.id, '  Demo  ')).name).toBe('Demo');
    await expect(service.rename(entry.id, '   ')).rejects.toThrow('empty');
  });

  it('duplicates into a new entry', async () => {
    const service = makeService();
    const entry = await service.save({ code: 'class A {}', name: 'A.java' });
    const copy = await service.duplicate(entry.id);
    expect(copy.id).not.toBe(entry.id);
    expect(copy.code).toBe(entry.code);
    expect(copy.name).toBe('A.java (copy)');
  });

  it('removes entries', async () => {
    const service = makeService();
    const entry = await service.save({ code: 'class A {}' });
    await service.remove(entry.id);
    expect(await service.list()).toHaveLength(0);
  });

  it('remembers the last execution status without changing the modified time', async () => {
    const service = makeService();
    const entry = await service.save({ code: 'class A {}' });
    await service.setExecutionStatus(entry.id, 'COMPLETED');
    const [stored] = await service.list();
    expect(stored.lastExecutionStatus).toBe('COMPLETED');
    expect(stored.updatedAt).toBe(entry.updatedAt);
  });

  it('restores a revision and keeps the current code as a revision', async () => {
    const service = makeService();
    const first = await service.save({ code: 'old' });
    const second = await service.save({ id: first.id, code: 'new' });
    const restored = await service.restoreRevision(second.id, 0);
    expect(restored.code).toBe('old');
    expect(restored.revisions[0].code).toBe('new');
  });
});

describe('search and sort', () => {
  const base = { language: 'java' as const, lastExecutionStatus: null, revisions: [], createdAt: 0 };
  const entries = [
    { ...base, id: '1', name: 'Zeta', code: 'class Zeta {}', updatedAt: 30 },
    { ...base, id: '2', name: 'alpha', code: 'int total = 0;', updatedAt: 10 },
    { ...base, id: '3', name: 'Mid', code: 'class Mid {}', updatedAt: 20 },
  ];

  it('searches name and code case-insensitively', () => {
    expect(searchEntries(entries, 'ALPHA').map((e) => e.id)).toEqual(['2']);
    expect(searchEntries(entries, 'total').map((e) => e.id)).toEqual(['2']);
    expect(searchEntries(entries, '')).toHaveLength(3);
  });

  it('sorts by recent activity and by name', () => {
    expect(sortEntries(entries, 'recent').map((e) => e.id)).toEqual(['1', '3', '2']);
    expect(sortEntries(entries, 'name').map((e) => e.id)).toEqual(['2', '3', '1']);
  });
});