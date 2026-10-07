import { History, Settings, X } from 'lucide-react';
import { useEffect, useRef } from 'react';
import { useUiStore } from '../stores/uiStore';
import { HistoryPanel } from './HistoryPanel';
import { SettingsPanel } from './SettingsPanel';
import { Toast } from './Toast';

export function Drawer() {
  const open = useUiStore((s) => s.drawerOpen);
  const tab = useUiStore((s) => s.drawerTab);
  const setTab = useUiStore((s) => s.setDrawerTab);
  const close = useUiStore((s) => s.closeDrawer);
  const ref = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const element = ref.current;
    if (!element) return;
    if (open && !element.open) element.showModal();
    else if (!open && element.open) element.close();
  }, [open]);

  const isHistory = tab === 'history';

  return (
    <dialog
      ref={ref}
      className="drawer"
      aria-labelledby="drawer-title"
      onClose={close}
      onClick={(event) => {
        // A click on the dimmed backdrop targets the <dialog> element itself.
        if (event.target === event.currentTarget) close();
      }}
    >
      {open && (
        <div className="flex h-full flex-col p-6">
          <div className="flex items-center justify-between border-b border-stone-200 pb-4 dark:border-stone-800">
            <div className="flex items-center gap-2">
              {isHistory ? (
                <History className="h-5 w-5 text-java-500 dark:text-java-200" aria-hidden="true" />
              ) : (
                <Settings className="h-5 w-5 text-java-500 dark:text-java-200" aria-hidden="true" />
              )}
              <h2 id="drawer-title" className="text-lg font-bold text-stone-900 dark:text-stone-50">
                {isHistory ? 'Saved Programs' : 'Settings'}
              </h2>
            </div>
            <button
              onClick={close}
              className="rounded-lg p-1 text-stone-500 hover:bg-stone-100 hover:text-stone-800 dark:hover:bg-stone-800 dark:hover:text-stone-100"
              aria-label="Close"
            >
              <X className="h-5 w-5" aria-hidden="true" />
            </button>
          </div>

          <div className="mt-3 flex gap-2" role="tablist" aria-label="Drawer sections">
            <button
              role="tab"
              aria-selected={isHistory}
              className={`chip${isHistory ? ' chip-active' : ''}`}
              onClick={() => setTab('history')}
            >
              History
            </button>
            <button
              role="tab"
              aria-selected={!isHistory}
              className={`chip${!isHistory ? ' chip-active' : ''}`}
              onClick={() => setTab('settings')}
            >
              Settings
            </button>
          </div>

          <div className="mt-4 flex min-h-0 flex-1 flex-col overflow-y-auto" role="tabpanel">
            {isHistory ? <HistoryPanel /> : <SettingsPanel />}
          </div>

          <div className="flex justify-end border-t border-stone-200 pt-4 dark:border-stone-800">
            <button className="btn btn-outline" onClick={close}>
              Close
            </button>
          </div>
        </div>
      )}
      <Toast inDrawer />
    </dialog>
  );
}