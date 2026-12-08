import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import { mediaApi } from '../api/media';

interface Props {
  /** Ausgewählte Medien-IDs (bei {@code multiple=false} höchstens eine). */
  value: string[];
  onChange: (ids: string[]) => void;
  multiple?: boolean;
}

/** Bildauswahl aus der Medienbibliothek für Sektionsfelder (ADR-020 Kapitel 4). */
export default function MediaSelect({ value, onChange, multiple = false }: Props) {
  const { t } = useTranslation();
  const [open, setOpen] = useState(false);
  const { data: mediaPage } = useQuery({
    queryKey: ['media-picker'],
    queryFn: () => mediaApi.list({ page: 0, size: 50 }),
  });
  const images = mediaPage?.content.filter((m) => m.mimeType.startsWith('image/')) ?? [];
  const byId = new Map(images.map((m) => [m.id, m]));

  const toggle = (id: string) => {
    if (multiple) {
      onChange(value.includes(id) ? value.filter((v) => v !== id) : [...value, id]);
    } else {
      onChange(value[0] === id ? [] : [id]);
      setOpen(false);
    }
  };

  return (
    <div>
      <div className="flex flex-wrap gap-2 items-center">
        {value.map((id) => {
          const m = byId.get(id);
          return (
            <div key={id} className="relative group">
              {m ? (
                <img src={m.url} alt={m.originalName} className="h-14 w-14 rounded-lg object-cover border border-gray-200" />
              ) : (
                <div className="h-14 w-14 rounded-lg border border-dashed border-red-300 text-[10px] text-red-500 flex items-center justify-center text-center">
                  {t('media.missing')}
                </div>
              )}
              <button
                type="button"
                onClick={() => onChange(value.filter((v) => v !== id))}
                className="absolute -top-1.5 -right-1.5 h-5 w-5 rounded-full bg-gray-800 text-white text-xs leading-none hidden group-hover:block"
                aria-label={t('common.remove')}
              >
                ×
              </button>
            </div>
          );
        })}
        <button
          type="button"
          onClick={() => setOpen((o) => !o)}
          className="text-xs px-3 py-1.5 rounded-lg border border-gray-300 text-gray-600 hover:border-blue-400"
        >
          {open ? t('common.close') : multiple ? t('media.addImages') : value.length ? t('media.changeImage') : t('media.chooseImage')}
        </button>
      </div>

      {open && (
        <div className="mt-2 p-2 border border-gray-200 rounded-lg bg-gray-50 flex flex-wrap gap-2 max-h-56 overflow-y-auto">
          {images.length === 0 && <p className="text-xs text-gray-500 p-2">{t('media.noImages')}</p>}
          {images.map((m) => (
            <button
              key={m.id}
              type="button"
              onClick={() => toggle(m.id)}
              title={m.originalName}
              className={`rounded-lg border-2 overflow-hidden ${
                value.includes(m.id) ? 'border-blue-600 shadow-md' : 'border-transparent hover:border-gray-300'
              }`}
            >
              <img src={m.url} alt={m.originalName} className="h-14 w-14 object-cover" />
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
