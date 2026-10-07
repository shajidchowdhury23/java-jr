import { create } from 'zustand';

type DialogResult = boolean | string | null;

export interface DialogRequest {
  kind: 'confirm' | 'prompt';
  title: string;
  message?: string;
  defaultValue?: string;
  confirmLabel: string;
  danger?: boolean;
  resolve: (value: DialogResult) => void;
}

interface DialogState {
  current: DialogRequest | null;
  open: (request: DialogRequest) => void;
  close: () => void;
}

export const useDialogStore = create<DialogState>()((set, get) => ({
  current: null,
  open: (request) => {
    get().current?.resolve(null); // a newer dialog cancels the older one
    set({ current: request });
  },
  close: () => set({ current: null }),
}));

export function confirmDialog(options: {
  title: string;
  message: string;
  confirmLabel?: string;
  danger?: boolean;
}): Promise<boolean> {
  return new Promise((resolve) =>
    useDialogStore.getState().open({
      kind: 'confirm',
      title: options.title,
      message: options.message,
      confirmLabel: options.confirmLabel ?? 'Confirm',
      danger: options.danger,
      resolve: (value) => resolve(value === true),
    }),
  );
}

export function promptDialog(options: {
  title: string;
  defaultValue?: string;
  confirmLabel?: string;
}): Promise<string | null> {
  return new Promise((resolve) =>
    useDialogStore.getState().open({
      kind: 'prompt',
      title: options.title,
      defaultValue: options.defaultValue,
      confirmLabel: options.confirmLabel ?? 'OK',
      resolve: (value) => resolve(typeof value === 'string' ? value : null),
    }),
  );
}