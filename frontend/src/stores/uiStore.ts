import { create } from 'zustand';

export type DrawerTab = 'history' | 'settings';
export type PanelTab = 'terminal' | 'diagnostics';

interface UiState {
  drawerOpen: boolean;
  drawerTab: DrawerTab;
  panelTab: PanelTab;
  /** Incremented whenever stored history changes so lists reload. */
  historyVersion: number;
  searchFocusNonce: number;
  notice: string | null;
  openDrawer: (tab: DrawerTab) => void;
  closeDrawer: () => void;
  toggleDrawer: (tab: DrawerTab) => void;
  setDrawerTab: (tab: DrawerTab) => void;
  setPanelTab: (tab: PanelTab) => void;
  bumpHistory: () => void;
  focusHistorySearch: () => void;
  flash: (message: string) => void;
}

let noticeTimer: ReturnType<typeof setTimeout> | undefined;

export const useUiStore = create<UiState>()((set, get) => ({
  drawerOpen: false,
  drawerTab: 'history',
  panelTab: 'terminal',
  historyVersion: 0,
  searchFocusNonce: 0,
  notice: null,
  openDrawer: (drawerTab) => set({ drawerOpen: true, drawerTab }),
  closeDrawer: () => set({ drawerOpen: false }),
  toggleDrawer: (tab) => {
    const { drawerOpen, drawerTab } = get();
    set(drawerOpen && drawerTab === tab ? { drawerOpen: false } : { drawerOpen: true, drawerTab: tab });
  },
  setDrawerTab: (drawerTab) => set({ drawerTab }),
  setPanelTab: (panelTab) => set({ panelTab }),
  bumpHistory: () => set((s) => ({ historyVersion: s.historyVersion + 1 })),
  focusHistorySearch: () =>
    set((s) => ({ drawerOpen: true, drawerTab: 'history', searchFocusNonce: s.searchFocusNonce + 1 })),
  flash: (notice) => {
    set({ notice });
    clearTimeout(noticeTimer);
    noticeTimer = setTimeout(() => set({ notice: null }), 3000);
  },
}));