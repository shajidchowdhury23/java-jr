import { openDB, type DBSchema, type IDBPDatabase } from 'idb';
import type { HistoryEntry, HistoryRepository } from './types';

interface JavaJrDb extends DBSchema {
  entries: {
    key: string;
    value: HistoryEntry;
    indexes: { 'by-updated': number };
  };
}

const DB_VERSION = 1;

export class LocalHistoryRepository implements HistoryRepository {
  private db: Promise<IDBPDatabase<JavaJrDb>> | null = null;

  constructor(private readonly dbName = 'java-jr') {}

  /** Opens lazily so the app still starts when IndexedDB is unavailable. */
  private open(): Promise<IDBPDatabase<JavaJrDb>> {
    if (!this.db) {
      this.db = openDB<JavaJrDb>(this.dbName, DB_VERSION, {
        upgrade(db) {
          const store = db.createObjectStore('entries', { keyPath: 'id' });
          store.createIndex('by-updated', 'updatedAt');
        },
      }).catch((error: unknown) => {
        this.db = null;
        throw error;
      });
    }
    return this.db;
  }

  async getAll(): Promise<HistoryEntry[]> {
    return (await this.open()).getAll('entries');
  }

  async get(id: string): Promise<HistoryEntry | undefined> {
    return (await this.open()).get('entries', id);
  }

  async put(entry: HistoryEntry): Promise<void> {
    await (await this.open()).put('entries', entry);
  }

  async delete(id: string): Promise<void> {
    await (await this.open()).delete('entries', id);
  }
}