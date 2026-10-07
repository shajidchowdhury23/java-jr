import { saveDraft } from './draft';
import { useEditorStore } from './editorStore';

/** Debounced autosave of the working draft so a refresh never loses code. */
export function startDraftPersistence(): () => void {
  let timer: ReturnType<typeof setTimeout> | undefined;

  const flush = () => {
    const s = useEditorStore.getState();
    saveDraft({ code: s.code, savedCode: s.savedCode, docId: s.docId, docName: s.docName });
  };

  const unsubscribe = useEditorStore.subscribe((state, previous) => {
    if (
      state.code === previous.code &&
      state.savedCode === previous.savedCode &&
      state.docId === previous.docId &&
      state.docName === previous.docName
    ) {
      return;
    }
    clearTimeout(timer);
    timer = setTimeout(flush, 400);
  });

  window.addEventListener('pagehide', flush);

  return () => {
    unsubscribe();
    clearTimeout(timer);
    window.removeEventListener('pagehide', flush);
    flush();
  };
}