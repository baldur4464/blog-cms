import { useCallback, useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { ACCEPTED_FILES, mediaApi, type MediaFilter, type MediaResponse, type MediaSort, type MediaTypeFilter } from '../api/media';
import { useAuth } from '../auth/AuthContext';
import { useToast } from '../components/Toast';
import MediaDetails from './MediaDetails';
import MediaFilters from './MediaFilters';
import MediaGrid from './MediaGrid';
import { useMediaUpload } from './useMediaUpload';

/** Mediathek: Raster, Suche/Filter, Mehrfach-Upload und Detail-Panel (ADR-021 Kapitel 9.1). */
export default function MediaPage() {
  const { t } = useTranslation();
  const { user } = useAuth();
  const { showToast } = useToast();
  const queryClient = useQueryClient();
  const fileRef = useRef<HTMLInputElement>(null);
  const [params, setParams] = useSearchParams();
  const [active, setActive] = useState<MediaResponse | null>(null);

  // Filter in der URL halten, damit Zurück/Neuladen den Stand behält
  const filter = useMemo<MediaFilter>(
    () => ({
      q: params.get('q') ?? undefined,
      type: (params.get('type') as MediaTypeFilter | null) ?? undefined,
      month: params.get('month') ?? undefined,
      sort: (params.get('sort') as MediaSort | null) ?? undefined,
    }),
    [params],
  );
  const setFilter = useCallback(
    (f: MediaFilter) => {
      const next = new URLSearchParams();
      Object.entries(f).forEach(([k, v]) => v && next.set(k, v));
      setParams(next, { replace: true });
    },
    [setParams],
  );

  const { items: uploads, upload, dismiss } = useMediaUpload(setActive);

  const regenerate = useMutation({
    mutationFn: mediaApi.regenerate,
    onSuccess: ({ processed }) => {
      queryClient.invalidateQueries({ queryKey: ['media'] });
      showToast(t('media.regenerated', { count: processed }));
    },
    onError: () => showToast(t('media.regenerateError'), 'error'),
  });

  return (
    <div className="p-8">
      <div className="flex flex-wrap items-center justify-between gap-3 mb-6">
        <h1 className="text-xl font-semibold text-gray-900">{t('media.title')}</h1>
        <div className="flex items-center gap-2">
          {user?.role === 'ADMIN' && (
            <button
              type="button"
              onClick={() => confirm(t('media.confirmRegenerate')) && regenerate.mutate()}
              disabled={regenerate.isPending}
              title={t('media.regenerateHint')}
              className="text-sm px-3 py-2 rounded-lg border border-gray-300 text-gray-700 hover:border-blue-400 disabled:opacity-50"
            >
              {regenerate.isPending ? t('media.regenerating') : t('media.regenerate')}
            </button>
          )}
          <input
            ref={fileRef}
            type="file"
            multiple
            accept={ACCEPTED_FILES}
            className="hidden"
            onChange={(e) => {
              if (e.target.files?.length) upload(e.target.files);
              e.target.value = '';
            }}
          />
          <button
            type="button"
            onClick={() => fileRef.current?.click()}
            className="bg-blue-600 hover:bg-blue-700 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
          >
            {t('media.upload')}
          </button>
        </div>
      </div>

      <div className="mb-4">
        <MediaFilters value={filter} onChange={setFilter} />
      </div>
      <p className="text-xs text-gray-500 mb-3">{t('media.uploadHint')}</p>

      <div className="flex gap-6 items-start">
        <div className="flex-1 min-w-0">
          <MediaGrid
            filter={filter}
            selectedIds={[]}
            activeId={active?.id}
            onItemClick={(m) => setActive((a) => (a?.id === m.id ? null : m))}
            uploads={uploads}
            onDismissUpload={dismiss}
            onDropFiles={upload}
          />
        </div>

        {active && (
          <>
            {/* Mobil als Overlay, ab lg als feste Spalte */}
            <div className="fixed inset-0 z-30 bg-black/30 lg:hidden" onClick={() => setActive(null)} />
            <aside className="fixed inset-y-0 right-0 z-40 w-full max-w-sm overflow-y-auto bg-white p-5 shadow-xl lg:static lg:z-auto lg:w-80 lg:shrink-0 lg:rounded-xl lg:border lg:border-gray-200 lg:shadow-sm lg:sticky lg:top-4 lg:max-h-[calc(100vh-2rem)]">
              <MediaDetails media={active} onClose={() => setActive(null)} onDeleted={() => setActive(null)} />
            </aside>
          </>
        )}
      </div>
    </div>
  );
}
