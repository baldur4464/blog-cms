import { useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { isImage, mediaApi, type MediaResponse } from '../../api/media';
import { useToast } from '../Toast';
import EditorDialog from './EditorDialog';

const PAGE_SIZE = 24;

interface Props {
  /** Vorausgewähltes Medium, z. B. nach Upload per Drag & Drop / Einfügen. */
  initial?: MediaResponse;
  onClose: () => void;
  /** {@code alt} ist bei Nicht-Bildern der Linktext. */
  onInsert: (media: MediaResponse, alt: string) => void;
  /** Auswahlmodus (z. B. Titelbild): nur Bilder, kein Alt-/Linktext. */
  imagesOnly?: boolean;
  title?: string;
  submitLabel?: string;
}

/** Medien-Picker mit Upload für den Editor (ADR-019 Kapitel 4). */
export default function MediaPickerDialog({ initial, onClose, onInsert, imagesOnly = false, title, submitLabel }: Props) {
  const { t } = useTranslation();
  const { showToast } = useToast();
  const queryClient = useQueryClient();
  const fileInput = useRef<HTMLInputElement>(null);
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState<MediaResponse | undefined>(initial);
  const [alt, setAlt] = useState('');

  const { data } = useQuery({
    queryKey: ['media', 'editor-picker', page],
    queryFn: () => mediaApi.list({ page, size: PAGE_SIZE }),
  });

  const upload = useMutation({
    mutationFn: mediaApi.upload,
    onSuccess: (media) => {
      queryClient.invalidateQueries({ queryKey: ['media'] });
      queryClient.invalidateQueries({ queryKey: ['media-picker'] });
      setPage(0);
      select(media);
    },
    onError: () => showToast(t('media.uploadHint'), 'error'),
  });

  const select = (m: MediaResponse) => {
    setSelected(m);
    setAlt(isImage(m) ? '' : m.originalName);
  };

  const items = (data?.content ?? []).filter((m) => !imagesOnly || isImage(m));
  const totalPages = data?.totalPages ?? 1;

  return (
    <EditorDialog
      wide
      title={title ?? t('editor.mediaTitle')}
      submitLabel={submitLabel ?? t('editor.insert')}
      submitDisabled={!selected}
      onClose={onClose}
      onSubmit={() => selected && onInsert(selected, alt.trim())}
    >
      <div className="flex items-center justify-between gap-2">
        <button
          type="button"
          disabled={upload.isPending}
          onClick={() => fileInput.current?.click()}
          className="text-sm px-3 py-1.5 rounded-lg border border-gray-300 text-gray-700 hover:border-blue-400 disabled:opacity-50"
        >
          {upload.isPending ? t('media.uploading') : t('media.upload')}
        </button>
        <input
          ref={fileInput}
          type="file"
          accept={imagesOnly ? 'image/*' : 'image/*,application/pdf'}
          className="hidden"
          onChange={(e) => {
            const file = e.target.files?.[0];
            if (file) upload.mutate(file);
            e.target.value = '';
          }}
        />
        {totalPages > 1 && (
          <div className="flex items-center gap-2 text-xs text-gray-500">
            <button type="button" disabled={page === 0} onClick={() => setPage((p) => p - 1)} className="disabled:opacity-30">
              {t('common.prev')}
            </button>
            <span>
              {page + 1} / {totalPages}
            </span>
            <button
              type="button"
              disabled={page >= totalPages - 1}
              onClick={() => setPage((p) => p + 1)}
              className="disabled:opacity-30"
            >
              {t('common.next')}
            </button>
          </div>
        )}
      </div>

      <div className="grid grid-cols-4 sm:grid-cols-6 gap-2">
        {items.length === 0 && <p className="col-span-full text-sm text-gray-500">{t('media.empty')}</p>}
        {items.map((m) => (
          <button
            key={m.id}
            type="button"
            onClick={() => select(m)}
            onDoubleClick={() => onInsert(m, isImage(m) ? alt.trim() : m.originalName)}
            title={m.originalName}
            className={`aspect-square rounded-lg border-2 overflow-hidden bg-gray-50 ${
              selected?.id === m.id ? 'border-blue-600 shadow-md' : 'border-transparent hover:border-gray-300'
            }`}
          >
            {isImage(m) ? (
              <img src={m.url} alt={m.originalName} className="h-full w-full object-cover" />
            ) : (
              <span className="flex h-full items-center justify-center p-1 text-[10px] text-gray-600 break-all">
                📄 {m.originalName}
              </span>
            )}
          </button>
        ))}
      </div>

      {selected && !imagesOnly && (
        <div className="flex gap-3 items-start border-t border-gray-100 pt-4">
          {isImage(selected) && <img src={selected.url} alt="" className="h-20 w-20 rounded-lg object-cover border border-gray-200" />}
          <div className="flex-1">
            <label className="block text-xs font-medium text-gray-600 mb-1">
              {isImage(selected) ? t('editor.altText') : t('editor.linkText')}
            </label>
            <input
              autoFocus
              value={alt}
              onChange={(e) => setAlt(e.target.value)}
              className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
            {isImage(selected) && <p className="text-xs text-gray-500 mt-1">{t('editor.altHint')}</p>}
          </div>
        </div>
      )}
    </EditorDialog>
  );
}
