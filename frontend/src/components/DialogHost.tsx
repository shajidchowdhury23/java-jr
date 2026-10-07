import { useEffect, useRef, useState } from 'react';
import { useDialogStore } from '../stores/dialogStore';

export function DialogHost() {
  const current = useDialogStore((s) => s.current);
  const close = useDialogStore((s) => s.close);
  const ref = useRef<HTMLDialogElement>(null);
  const [value, setValue] = useState('');

  useEffect(() => {
    const element = ref.current;
    if (!element) return;
    if (current) {
      setValue(current.defaultValue ?? '');
      if (!element.open) element.showModal();
    } else if (element.open) {
      element.close();
    }
  }, [current]);

  const cancelValue = current?.kind === 'confirm' ? false : null;

  const finish = (result: boolean | string | null) => {
    current?.resolve(result);
    close();
  };

  return (
    <dialog
      ref={ref}
      className="dialog"
      aria-labelledby="dialog-title"
      onCancel={(event) => {
        event.preventDefault();
        finish(cancelValue);
      }}
    >
      {current && (
        <form
          onSubmit={(event) => {
            event.preventDefault();
            finish(current.kind === 'confirm' ? true : value.trim());
          }}
        >
          <h2 id="dialog-title" className="text-base font-bold text-stone-900 dark:text-stone-50">
            {current.title}
          </h2>
          {current.message && (
            <p className="mt-2 text-xs leading-relaxed text-stone-600 dark:text-stone-400">{current.message}</p>
          )}
          {current.kind === 'prompt' && (
            <input
              autoFocus
              className="input mt-3"
              value={value}
              maxLength={100}
              aria-label={current.title}
              onChange={(event) => setValue(event.target.value)}
            />
          )}
          <div className="mt-5 flex justify-end gap-2">
            <button type="button" className="btn btn-outline" onClick={() => finish(cancelValue)}>
              Cancel
            </button>
            <button type="submit" className={`btn ${current.danger ? 'btn-danger' : 'btn-run'}`}>
              {current.confirmLabel}
            </button>
          </div>
        </form>
      )}
    </dialog>
  );
}