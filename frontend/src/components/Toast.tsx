import { useUiStore } from '../stores/uiStore';

interface Props {
  /** One instance lives inside the drawer dialog so messages stay visible above its backdrop. */
  inDrawer: boolean;
}

export function Toast({ inDrawer }: Props) {
  const notice = useUiStore((s) => s.notice);
  const drawerOpen = useUiStore((s) => s.drawerOpen);
  const visible = inDrawer === drawerOpen;

  return (
    <div
      className="pointer-events-none fixed inset-x-0 bottom-6 z-[60] flex justify-center px-4"
      role="status"
      aria-live="polite"
    >
      {visible && notice && (
        <div className="rounded-full bg-stone-900 px-4 py-2 text-xs font-medium text-white shadow-xl dark:bg-stone-100 dark:text-stone-900">
          {notice}
        </div>
      )}
    </div>
  );
}