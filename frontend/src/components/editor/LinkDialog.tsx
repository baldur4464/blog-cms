import { useState, useId } from 'react';
import { useTranslation } from 'react-i18next';
import EditorDialog from './EditorDialog';

interface Props {
  initialUrl: string;
  /** Text nur abfragen, wenn keine Auswahl besteht (sonst wird die Auswahl verlinkt). */
  askText: boolean;
  onClose: () => void;
  onSubmit: (url: string, text: string) => void;
  onRemove?: () => void;
}

const inputClass =
  'w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500';

export default function LinkDialog({ initialUrl, askText, onClose, onSubmit, onRemove }: Props) {
  const { t } = useTranslation();
  const fid = useId();
  const [url, setUrl] = useState(initialUrl);
  const [text, setText] = useState('');

  return (
    <EditorDialog
      title={t('editor.linkTitle')}
      submitLabel={t('editor.apply')}
      submitDisabled={!url.trim() || (askText && !text.trim())}
      onClose={onClose}
      onSubmit={() => onSubmit(url.trim(), text.trim())}
    >
      <div>
        <label htmlFor={`${fid}-url`} className="block text-xs font-medium text-gray-600 mb-1">{t('editor.linkUrl')}</label>
        <input id={`${fid}-url`} autoFocus value={url} onChange={(e) => setUrl(e.target.value)} placeholder="https://… / /blog/…" className={inputClass} />
      </div>
      {askText && (
        <div>
          <label htmlFor={`${fid}-text`} className="block text-xs font-medium text-gray-600 mb-1">{t('editor.linkText')}</label>
          <input id={`${fid}-text`} value={text} onChange={(e) => setText(e.target.value)} className={inputClass} />
        </div>
      )}
      {onRemove && (
        <button type="button" onClick={onRemove} className="text-xs text-red-500 hover:text-red-700">
          {t('editor.linkRemove')}
        </button>
      )}
    </EditorDialog>
  );
}
