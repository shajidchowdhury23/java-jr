import { Copy, History, Pencil, RotateCcw, Search, Trash2 } from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import {
  deleteHistoryEntry,
  duplicateHistoryEntry,
  openHistoryEntry,
  renameHistoryEntry,
  restoreHistoryRevision,
} from '../app/documentActions';
import { historyService } from '../history/historyInstance';
import type { SortOrder } from '../history/historyService';
import type { HistoryEntry } from '../history/types';
import { useEditorStore } from '../stores/editorStore';
import { useUiStore } from '../stores/uiStore';
import { formatDate, messageOf } from '../utils/format';
import { STATUS_INFO } from '../execution/statusInfo';

let lastHandledFocusNonce = 0;

export function HistoryPanel() {
  const [entries, setEntries] = useState<HistoryEntry[]>([]);
  const [query, setQuery] = useState('');
  const [sort, setSort] = useState<SortOrder>('recent');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [expandedId, setExpandedId] = useState<string | null>(null);

  const historyVersion = useUiStore((s) => s.historyVersion);
  const focusNonce = useUiStore((s) => s.searchFocusNonce);
  const openId = useEditorStore((s) => s.docId);
  const searchRef = useRef<HTMLInputElement>(null);

  const reload = useCallback(async () => {
    try {
      setEntries(await historyService.list(query, sort));
      setError(null);
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setLoading(false);
    }
  }, [query, sort]);

  useEffect(() => {
    void reload();
  }, [reload, historyVersion]);

  useEffect(() => {
    if (focusNonce > lastHandledFocusNonce) {
      lastHandledFocusNonce = focusNonce;
      // Wait one frame: the drawer dialog becomes visible right after this component mounts.
      requestAnimationFrame(() => searchRef.current?.focus());
    }
  }, [focusNonce]);

  return (
    <div className="flex min-h-0 flex-1 flex-col gap-3">
      <p className="text-xs text-stone-500 dark:text-stone-400">
        Programs are saved in this browser only; clearing site data removes them. Press Ctrl+S to save the current
        code, then click a program to open it.
      </p>

      <div className="flex gap-2">
        <div className="relative flex-1">
          <Search
            className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-stone-400"
            aria-hidden="true"
          />
          <input
            ref={searchRef}
            type="search"
            className="input pl-9"
            placeholder="Search saved programs"
            aria-label="Search saved programs"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </div>
        <select
          className="input !w-auto"
          aria-label="Sort programs"
          value={sort}
          onChange={(e) => setSort(e.target.value as SortOrder)}
        >
          <option value="recent">Recent</option>
          <option value="name">Name</option>
        </select>
      </div>

      {error && (
        <p role="alert" className="text-xs text-rose-700 dark:text-rose-400">
          Could not load history: {error}
        </p>
      )}
      {!loading && !error && entries.length === 0 && (
        <p className="py-8 text-center text-xs text-stone-500 dark:text-stone-400">
          {query ? 'No saved programs match your search.' : 'No saved programs yet.'}
        </p>
      )}

      <ul className="min-h-0 flex-1 space-y-3 overflow-y-auto pr-1">
        {entries.map((entry) => {
          const active = entry.id === openId;
          return (
            <li
              key={entry.id}
              className={`rounded-xl border p-3 transition-all ${
                active
                  ? 'border-java-500 bg-java-50 dark:bg-java-500/10'
                  : 'border-stone-200 bg-stone-50 hover:border-java-500/50 hover:bg-java-50/30 dark:border-stone-700 dark:bg-stone-800/60'
              }`}
            >
              <button
                className="block w-full text-left"
                onClick={() => void openHistoryEntry(entry)}
                aria-label={`Open ${entry.name}`}
                aria-current={active ? 'true' : undefined}
              >
                <span className="mb-1 flex items-center justify-between gap-2">
                  <span className="truncate text-xs font-bold text-stone-800 dark:text-stone-100">{entry.name}</span>
                  <span className="flex-none text-[10px] text-stone-500 dark:text-stone-400">
                    {formatDate(entry.updatedAt)}
                  </span>
                </span>
                <span className="mb-1.5 block text-[10px] font-medium uppercase tracking-wide text-stone-500 dark:text-stone-400">
                {entry.lastExecutionStatus ? STATUS_INFO[entry.lastExecutionStatus].label : 'Not run yet'}
                </span>
                <span className="line-clamp-2 whitespace-pre-wrap break-all rounded border border-stone-200/60 bg-white p-2 font-mono text-[11px] text-stone-500 dark:border-stone-700 dark:bg-stone-900 dark:text-stone-400">
                  {entry.code.slice(0, 120)}
                </span>
              </button>

              <div className="mt-2 flex flex-wrap gap-1.5">
                <button className="mini-btn" onClick={() => void renameHistoryEntry(entry)}>
                  <Pencil className="h-3 w-3" aria-hidden="true" /> Rename
                </button>
                <button className="mini-btn" onClick={() => void duplicateHistoryEntry(entry)}>
                  <Copy className="h-3 w-3" aria-hidden="true" /> Duplicate
                </button>
                <button
                  className="mini-btn"
                  disabled={entry.revisions.length === 0}
                  aria-expanded={expandedId === entry.id}
                  onClick={() => setExpandedId(expandedId === entry.id ? null : entry.id)}
                >
                  <History className="h-3 w-3" aria-hidden="true" /> Versions ({entry.revisions.length})
                </button>
                <button className="mini-btn mini-btn-danger" onClick={() => void deleteHistoryEntry(entry)}>
                  <Trash2 className="h-3 w-3" aria-hidden="true" /> Delete
                </button>
              </div>

              {expandedId === entry.id && (
                <ul className="mt-2 space-y-1 border-t border-stone-200 pt-2 text-[11px] dark:border-stone-700">
                  {entry.revisions.map((revision, index) => (
                    <li
                      key={`${revision.savedAt}-${index}`}
                      className="flex items-center justify-between text-stone-600 dark:text-stone-300"
                    >
                      <span>{formatDate(revision.savedAt)}</span>
                      <button className="mini-btn" onClick={() => void restoreHistoryRevision(entry, index)}>
                        <RotateCcw className="h-3 w-3" aria-hidden="true" /> Restore
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </li>
          );
        })}
      </ul>
    </div>
  );
}