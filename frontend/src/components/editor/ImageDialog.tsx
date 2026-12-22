import { useId, useState } from 'react';
import { useTranslation } from 'react-i18next';
import EditorDialog from './EditorDialog';
import { IMAGE_WIDTHS, type ImageWidth } from './formatting';

export interface ImageSettings {
  alt: string;
  caption: string | null;
  width: ImageWidth | null;
}

interface Props {
  initial: ImageSettings;
  /** Breitenstufen anbieten; in Sektionen bestimmt das Layout die Breite. */
  withWidth: boolean;
  onClose: () => void;
  onSubmit: (settings: ImageSettings) => void;
}

const inputClass =
  'w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500';
const labelClass = 'block text-xs font-medium text-gray-600 mb-1';

/** Alternativtext, Unterschrift und Breite des ausgewählten Bildes. */
export default function ImageDialog({ initial, withWidth, onClose, onSubmit }: Props) {
  const { t } = useTranslation();
  const fid = useId();
  const [alt, setAlt] = useState(initial.alt);
  const [caption, setCaption] = useState(initial.caption ?? '');
  const [width, setWidth] = useState<ImageWidth | null>(initial.width);

  return (
    <EditorDialog
      title={t('editor.imageSettings')}
      submitLabel={t('editor.apply')}
      onClose={onClose}
      onSubmit={() => onSubmit({ alt: alt.trim(), caption: caption.trim() || null, width })}
    >
      <div>
        <label htmlFor={`${fid}-alt`} className={labelClass}>{t('editor.altText')}</label>
        <input id={`${fid}-alt`} autoFocus value={alt} onChange={(e) => setAlt(e.target.value)} className={inputClass} />
        <p className="text-xs text-gray-500 mt-1">{t('editor.altHint')}</p>
      </div>
      <div>
        <label htmlFor={`${fid}-caption`} className={labelClass}>{t('editor.caption')}</label>
        <input id={`${fid}-caption`} value={caption} onChange={(e) => setCaption(e.target.value)} className={inputClass} />
      </div>
      {withWidth && (
        <div>
          <label htmlFor={`${fid}-width`} className={labelClass}>{t('editor.width')}</label>
          <select
            id={`${fid}-width`}
            value={width ?? ''}
            onChange={(e) => setWidth((e.target.value || null) as ImageWidth | null)}
            className={inputClass}
          >
            <option value="">{t('editor.widths.normal')}</option>
            {IMAGE_WIDTHS.map((w) => (
              <option key={w} value={w}>
                {t(`editor.widths.${w}`)}
              </option>
            ))}
          </select>
        </div>
      )}
    </EditorDialog>
  );
}
