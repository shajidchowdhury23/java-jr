import { useEffect, useState } from 'react';
import { historyService } from '../history/historyInstance';
import { useUiStore } from '../stores/uiStore';

/** Number of saved programs, for the header badge. */
export function useHistoryCount(): number {
  const [count, setCount] = useState(0);
  const version = useUiStore((s) => s.historyVersion);

  useEffect(() => {
    let cancelled = false;
    historyService
      .list()
      .then((entries) => {
        if (!cancelled) setCount(entries.length);
      })
      .catch(() => {
        if (!cancelled) setCount(0);
      });
    return () => {
      cancelled = true;
    };
  }, [version]);

  return count;
}