import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import { mediaApi, thumbUrl } from '../api/media';
import MediaLibraryDialog from '../media/MediaLibraryDialog';

interface Props {
  /** Ausgewählte Medien-IDs (bei {@code multiple=false} höchstens eine). */
  value: string[];
  onChange: (ids: string[]) => void;
  multiple?: boolean;
  /** Titel des Auswahl-Dialogs. */
  dialogTitle?: string;
  /** Vorschau-Format: quadratisch (Standard) oder breit (z. B. Titelbild). */
  wide?: boolean;
}

/**
 * Bildauswahl-Feld für Titelbild und Sektionsfelder (ADR-020 Kapitel 4, ADR-021 Kapitel 9.2):
 * Vorschau der Auswahl, Entfernen und Sortieren; Auswahl selbst im {@link MediaLibraryDialog}.
 */
export default function MediaSelect({ value, onChange, multiple = false, dialogTitle, wide = false }: Props) {
  const { t } = useTranslation();
  const [open, setOpen] = useState(false);

  // Ausgewählte Medien gezielt per ID laden – nicht aus der ersten Seite der Liste
  const { data, isLoading } = useQuery({
    queryKey: ['media', 'list', 'ids', value],
    queryFn: () => mediaApi.list({ ids: value, size: Math.max(value.length, 1) }),
    enabled: value.length > 0,
  });
  const byId = new Map((data?.content ?? []).map((m) => [m.id, m]));

  const move = (index: number, delta: number) => {
    const next = [...value];
    const [item] = next.splice(index, 1);
    next.splice(index + delta, 0, item);
    onChange(next);
  };

  const tileSize = wide ? 'h-16 w-24' : 'h-16 w-16';

  return (
    <div>
      <div className="flex flex-wrap gap-2 items-center">
        {value.map((id, index) => {
          const m = byId.get(id);
          return (
            <div key={id} className="relative group">
              {m ? (
                <img
                  src={thumbUrl(m)}
                  alt={m.altText ?? ''}
                  title={m.title}
                  className={`${tileSize} rounded-lg object-cover border border-gray-200`}
                />
              ) : (
                <div
                  className={`${tileSize} rounded-lg border border-dashed text-[10px] flex items-center justify-center text-center ${
                    isLoading ? 'border-gray-200 text-gray-400' : 'border-red-300 text-red-500'
                  }`}
                >
                  {isLoading ? '…' : t('media.missing')}
                </div>
              )}
              <button
                type="button"
                onClick={() => onChange(value.filter((v) => v !== id))}
                className="absolute -top-1.5 -right-1.5 h-5 w-5 rounded-full bg-gray-800 text-white text-xs leading-none hidden group-hover:block group-focus-within:block"
                aria-label={t('common.remove')}
              >
                ×
              </button>
              {multiple && value.length > 1 && (
                <div className="absolute bottom-0.5 inset-x-0.5 hidden group-hover:flex group-focus-within:flex justify-between">
                  <button
                    type="button"
                    disabled={index === 0}
                    onClick={() => move(index, -1)}
                    className="h-5 w-5 rounded bg-white/90 text-xs text-gray-700 shadow disabled:invisible"
                    aria-label={t('common.moveUp')}
                  >
                    ‹
                  </button>
                  <button
                    type="button"
                    disabled={index === value.length - 1}
                    onClick={() => move(index, 1)}
                    className="h-5 w-5 rounded bg-white/90 text-xs text-gray-700 shadow disabled:invisible"
                    aria-label={t('common.moveDown')}
                  >
                    ›
                  </button>
                </div>
              )}
            </div>
          );
        })}
        <button
          type="button"
          onClick={() => setOpen(true)}
          className="text-xs px-3 py-1.5 rounded-lg border border-gray-300 text-gray-600 hover:border-blue-400"
        >
          {multiple ? t('media.addImages') : value.length ? t('media.changeImage') : t('media.chooseImage')}
        </button>
      </div>

      {open && (
        <MediaLibraryDialog
          title={dialogTitle ?? (multiple ? t('media.addImages') : t('media.chooseImage'))}
          submitLabel={multiple ? t('media.applySelection') : t('media.chooseImage')}
          accept="image"
          multiple={multiple}
          selectedIds={value}
          onClose={() => setOpen(false)}
          onSelect={(media) => {
            onChange(media.map((m) => m.id));
            setOpen(false);
          }}
        />
      )}
    </div>
  );
}
