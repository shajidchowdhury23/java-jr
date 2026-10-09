import { deriveFileName } from '../utils/fileName';
import type { HistoryEntry, HistoryRepository } from './types';


import type { ExecutionStatus } from '../execution/types';

export const MAX_REVISIONS = 10;
export const MAX_NAME_LENGTH = 100;

export type SortOrder = 'recent' | 'name';

export interface SaveInput {
  id?: string | null;
  code: string;
  name?: string;
}

export function searchEntries(entries: HistoryEntry[], query: string): HistoryEntry[] {
  const q = query.trim().toLowerCase();
  if (!q) return entries;
  return entries.filter(
    (e) =>
      e.name.toLowerCase().includes(q) ||
      e.code.toLowerCase().includes(q) ||
      (e.description?.toLowerCase().includes(q) ?? false),
  );
}

export function sortEntries(entries: HistoryEntry[], order: SortOrder): HistoryEntry[] {
  const copy = [...entries];
  if (order === 'name') {
    copy.sort((a, b) => a.name.localeCompare(b.name, undefined, { sensitivity: 'base' }));
  } else {
    copy.sort((a, b) => b.updatedAt - a.updatedAt);
  }
  return copy;
}

export function normalizeName(raw: string): string {
  const name = raw.trim();
  if (!name) throw new Error('Name must not be empty.');
  if (name.length > MAX_NAME_LENGTH) {
    throw new Error(`Name must be at most ${MAX_NAME_LENGTH} characters.`);
  }
  return name;
}

export class HistoryService {
  constructor(
    private readonly repository: HistoryRepository,
    private readonly now: () => number = Date.now,
    private readonly newId: () => string = () => crypto.randomUUID(),
  ) {}

  async list(query = '', order: SortOrder = 'recent'): Promise<HistoryEntry[]> {
    return sortEntries(searchEntries(await this.repository.getAll(), query), order);
  }

  /** Creates a new entry, or updates the existing one (keeping the previous code as a revision). */
  async save(input: SaveInput): Promise<HistoryEntry> {
    const time = this.now();
    const existing = input.id ? await this.repository.get(input.id) : undefined;

    if (existing) {
      if (existing.code === input.code) return existing;
      const updated: HistoryEntry = {
        ...existing,
        code: input.code,
        name: input.name ? normalizeName(input.name) : existing.name,
        updatedAt: time,
        revisions: [{ code: existing.code, savedAt: existing.updatedAt }, ...existing.revisions].slice(
          0,
          MAX_REVISIONS,
        ),
      };
      await this.repository.put(updated);
      return updated;
    }

    const entry: HistoryEntry = {
      id: this.newId(),
      name: normalizeName(input.name ?? deriveFileName(input.code)),
      code: input.code,
      language: 'java',
      createdAt: time,
      updatedAt: time,
      lastExecutionStatus: null,
      revisions: [],
    };
    await this.repository.put(entry);
    return entry;
  }

  async rename(id: string, rawName: string): Promise<HistoryEntry> {
    const entry = await this.require(id);
    const updated = { ...entry, name: normalizeName(rawName), updatedAt: this.now() };
    await this.repository.put(updated);
    return updated;
  }

  async duplicate(id: string): Promise<HistoryEntry> {
    const entry = await this.require(id);
    const time = this.now();
    const copy: HistoryEntry = {
      ...entry,
      id: this.newId(),
      name: `${entry.name} (copy)`.slice(0, MAX_NAME_LENGTH),
      createdAt: time,
      updatedAt: time,
      lastExecutionStatus: null,
      revisions: [],
    };
    await this.repository.put(copy);
    return copy;
  }

  async remove(id: string): Promise<void> {
    await this.repository.delete(id);
  }



  /** Remembers how the last run ended. Not an edit, so the modified time stays the same. */
  async setExecutionStatus(id: string, status: ExecutionStatus): Promise<void> {
    const entry = await this.repository.get(id);
    if (!entry) return;
    await this.repository.put({ ...entry, lastExecutionStatus: status });
  }



  /** Restores an older revision; the current code becomes a revision so nothing is lost. */
  async restoreRevision(id: string, index: number): Promise<HistoryEntry> {
    const entry = await this.require(id);
    const revision = entry.revisions[index];
    if (!revision) throw new Error('That version no longer exists.');
    const restored: HistoryEntry = {
      ...entry,
      code: revision.code,
      updatedAt: this.now(),
      revisions: [
        { code: entry.code, savedAt: entry.updatedAt },
        ...entry.revisions.filter((_, i) => i !== index),
      ].slice(0, MAX_REVISIONS),
    };
    await this.repository.put(restored);
    return restored;
  }

  private async require(id: string): Promise<HistoryEntry> {
    const entry = await this.repository.get(id);
    if (!entry) throw new Error('Program not found. It may have been deleted.');
    return entry;
  }
}