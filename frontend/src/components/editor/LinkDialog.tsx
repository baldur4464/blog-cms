import { useState, useId } from 'react';
import { useTranslation } from 'react-i18next';
import EditorDialog from './EditorDialog';
import { BUTTONS, type ButtonStyle } from './formatting';

interface Props {
  initialUrl: string;
  initialButton: ButtonStyle | null;
  /** Text nur abfragen, wenn keine Auswahl besteht (sonst wird die Auswahl verlinkt). */
  askText: boolean;
  onClose: () => void;
  onSubmit: (url: string, text: string, button: ButtonStyle | null) => void;
  onRemove?: () => void;
}

const inputClass =
  'w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500';

export default function LinkDialog({ initialUrl, initialButton, askText, onClose, onSubmit, onRemove }: Props) {
  const { t } = useTranslation();
  const fid = useId();
  const [url, setUrl] = useState(initialUrl);
  const [text, setText] = useState('');
  const [button, setButton] = useState<ButtonStyle | null>(initialButton);

  return (
    <EditorDialog
      title={t('editor.linkTitle')}
      submitLabel={t('editor.apply')}
      submitDisabled={!url.trim() || (askText && !text.trim())}
      onClose={onClose}
      onSubmit={() => onSubmit(url.trim(), text.trim(), button)}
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
      <div>
        <label htmlFor={`${fid}-style`} className="block text-xs font-medium text-gray-600 mb-1">{t('editor.linkStyle')}</label>
        <select
          id={`${fid}-style`}
          value={button ?? ''}
          onChange={(e) => setButton((e.target.value || null) as ButtonStyle | null)}
          className={inputClass}
        >
          <option value="">{t('editor.linkStyles.text')}</option>
          {BUTTONS.map((b) => (
            <option key={b} value={b}>
              {t(`editor.linkStyles.${b}`)}
            </option>
          ))}
        </select>
      </div>
      {onRemove && (
        <button type="button" onClick={onRemove} className="text-xs text-red-500 hover:text-red-700">
          {t('editor.linkRemove')}
        </button>
      )}
    </EditorDialog>
  );
}
