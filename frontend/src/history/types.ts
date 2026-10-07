export type ExecutionStatus =
  | 'COMPLETED'
  | 'COMPILATION_ERROR'
  | 'RUNTIME_ERROR'
  | 'TIMEOUT'
  | 'CANCELLED'
  | 'SYSTEM_ERROR';

export interface Revision {
  code: string;
  savedAt: number;
}

export interface HistoryEntry {
  id: string;
  name: string;
  code: string;
  language: 'java';
  description?: string;
  createdAt: number;
  updatedAt: number;
  lastExecutionStatus: ExecutionStatus | null;
  revisions: Revision[];
}

/** Persistence port. Local (IndexedDB) today; a cloud implementation can be added later. */
export interface HistoryRepository {
  getAll(): Promise<HistoryEntry[]>;
  get(id: string): Promise<HistoryEntry | undefined>;
  put(entry: HistoryEntry): Promise<void>;
  delete(id: string): Promise<void>;
}