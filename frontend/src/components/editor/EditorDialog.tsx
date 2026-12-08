import { type FormEvent, type ReactNode, useEffect } from 'react';
import { createPortal } from 'react-dom';
import { useTranslation } from 'react-i18next';

interface Props {
  title: string;
  onClose: () => void;
  onSubmit: () => void;
  submitLabel: string;
  submitDisabled?: boolean;
  wide?: boolean;
  children: ReactNode;
}

/**
 * Modaler Dialog für Editor-Aktionen mit eigenem Formular.
 *
 * Wird per Portal direkt unter {@code <body>} gerendert: Der Editor steht meist
 * in einem Formular (Beitrag, Seite), und ein im DOM verschachteltes {@code <form>}
 * schickt der Browser nativ ab, ohne dass React-Handler greifen – die Seite lädt neu.
 * React-Events folgen trotz Portal dem Komponentenbaum, daher wird Submit zusätzlich
 * gestoppt, damit es nicht beim äußeren Formular ankommt.
 */
export default function EditorDialog({ title, onClose, onSubmit, submitLabel, submitDisabled, wide, children }: Props) {
  const { t } = useTranslation();

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose();
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    e.stopPropagation();
    if (!submitDisabled) onSubmit();
  };

  return createPortal(
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" onMouseDown={onClose}>
      <form
        onSubmit={handleSubmit}
        onMouseDown={(e) => e.stopPropagation()}
        className={`bg-white rounded-xl shadow-xl w-full ${wide ? 'max-w-3xl' : 'max-w-md'} max-h-[90vh] flex flex-col`}
      >
        <div className="px-5 py-3 border-b border-gray-200 font-semibold text-gray-900">{title}</div>
        <div className="p-5 overflow-y-auto space-y-4">{children}</div>
        <div className="px-5 py-3 border-t border-gray-200 flex justify-end gap-2">
          <button type="button" onClick={onClose} className="text-sm text-gray-500 hover:text-gray-700 px-3 py-2">
            {t('common.cancel')}
          </button>
          <button
            type="submit"
            disabled={submitDisabled}
            className="bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium px-4 py-2 rounded-lg"
          >
            {submitLabel}
          </button>
        </div>
      </form>
    </div>,
    document.body,
  );
}
