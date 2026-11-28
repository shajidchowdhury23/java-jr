import { useSyncExternalStore } from 'react';

const COMPUTER_POINTER = '(hover: hover) and (pointer: fine)';

function subscribe(onChange: () => void): () => void {
  const query = window.matchMedia(COMPUTER_POINTER);
  query.addEventListener('change', onChange);
  return () => query.removeEventListener('change', onChange);
}

/** True on phones and tablets: the main pointer is a finger, not a mouse or trackpad. */
export function useTouchDevice(): boolean {
  return useSyncExternalStore(
    subscribe,
    () => !window.matchMedia(COMPUTER_POINTER).matches,
    () => false,
  );
}