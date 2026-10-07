const KEY = 'javajr.draft.v1';

export interface Draft {
  code: string;
  savedCode: string;
  docId: string | null;
  docName: string | null;
}

export function loadDraft(): Draft | null {
  try {
    const raw = localStorage.getItem(KEY);
    if (!raw) return null;
    const data = JSON.parse(raw) as Partial<Draft>;
    if (typeof data.code !== 'string') return null;
    return {
      code: data.code,
      savedCode: typeof data.savedCode === 'string' ? data.savedCode : '',
      docId: typeof data.docId === 'string' ? data.docId : null,
      docName: typeof data.docName === 'string' ? data.docName : null,
    };
  } catch {
    return null;
  }
}

export function saveDraft(draft: Draft): void {
  try {
    localStorage.setItem(KEY, JSON.stringify(draft));
  } catch {
    // Storage full or blocked (private mode): the draft is a best-effort convenience.
  }
}