import { createContext, useContext } from 'react';

// Context und Hook getrennt vom Provider (Toast.tsx), damit Fast Refresh funktioniert

export type ToastType = 'success' | 'error';

export interface ToastContextValue {
  showToast: (message: string, type?: ToastType) => void;
}

export const ToastContext = createContext<ToastContextValue | null>(null);

export function useToast(): ToastContextValue {
  const ctx = useContext(ToastContext);
  if (!ctx) throw new Error('useToast must be used within ToastProvider');
  return ctx;
}
