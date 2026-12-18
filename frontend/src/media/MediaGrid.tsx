import { useState, type DragEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { useInfiniteQuery } from '@tanstack/react-query';
import { isImage, mediaApi, thumbUrl, type MediaFilter, type MediaResponse } from '../api/media';
import type { UploadItem } from './useMediaUpload';

const PAGE_SIZE = 40;

interface Props {
  filter: MediaFilter;
  selectedIds: string[];
  /** Hervorgehoben, z. B. das im Detail-Panel angezeigte Medium. */
  activeId?: string;
  onItemClick: (media: MediaResponse) => void;
  onItemDoubleClick?: (media: MediaResponse) => void;
  uploads: UploadItem[];
  onDismissUpload: (key: string) => void;
  /** Dateien per Drag & Drop auf das Raster hochladen. */
  onDropFiles?: (files: FileList) => void;
  /** Kachelgröße; im Dialog etwas kleiner. */
  dense?: boolean;
}

/** Medien-Raster mit „Mehr laden" und Drop-Zone (ADR-021 Kapitel 9). */
export default function MediaGrid({
  filter,
  selectedIds,
  activeId,
  onItemClick,
  onItemDoubleClick,
  uploads,
  onDismissUpload,
  onDropFiles,
  dense = false,
}: Props) {
  const { t } = useTranslation();
  const [dragOver, setDragOver] = useState(false);

  const { data, isLoading, isError, fetchNextPage, hasNextPage, isFetchingNextPage } = useInfiniteQuery({
    queryKey: ['media', 'list', filter],
    queryFn: ({ pageParam }) => mediaApi.list({ ...filter, page: pageParam, size: PAGE_SIZE }),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.page + 1 < last.totalPages ? last.page + 1 : undefined),
  });

  const items = data?.pages.flatMap((p) => p.content) ?? [];
  const total = data?.pages[0]?.totalElements ?? 0;

  const dragHandlers = onDropFiles
    ? {
        onDragOver: (e: DragEvent) => {
          if (!e.dataTransfer.types.includes('Files')) return;
          e.preventDefault();
          setDragOver(true);
        },
        onDragLeave: (e: DragEvent) => {
          if (!e.currentTarget.contains(e.relatedTarget as Node)) setDragOver(false);
        },
        onDrop: (e: DragEvent) => {
          if (!e.dataTransfer.files.length) return;
          e.preventDefault();
          setDragOver(false);
          onDropFiles(e.dataTransfer.files);
        },
      }
    : {};

  const gridCols = dense
    ? 'grid-cols-3 sm:grid-cols-4 md:grid-cols-5'
    : 'grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6';

  return (
    <div
      {...dragHandlers}
      className={`relative min-h-48 rounded-xl transition-colors ${dragOver ? 'bg-blue-50 outline-2 outline-dashed outline-blue-400' : ''}`}
    >
      {dragOver && (
        <div className="pointer-events-none absolute inset-0 z-10 flex items-center justify-center text-sm font-medium text-blue-700">
          {t('media.dropHere')}
        </div>
      )}

      <div className={`grid ${gridCols} gap-3`}>
        {uploads.map((u) => (
          <div
            key={u.key}
            className={`aspect-square rounded-lg border flex flex-col items-center justify-center gap-2 p-2 text-center ${
              u.status === 'error' ? 'border-red-300 bg-red-50' : 'border-gray-200 bg-gray-50'
            }`}
          >
            <span className="text-[11px] text-gray-600 break-all line-clamp-2">{u.name}</span>
            {u.status === 'error' ? (
              <>
                <span className="text-[11px] text-red-600">{t('media.uploadFailedShort')}</span>
                <button type="button" onClick={() => onDismissUpload(u.key)} className="text-[11px] text-gray-500 underline">
                  {t('common.close')}
                </button>
              </>
            ) : (
              <div className="w-3/4 h-1.5 rounded-full bg-gray-200 overflow-hidden">
                <div className="h-full bg-blue-600 transition-all" style={{ width: `${u.progress}%` }} />
              </div>
            )}
          </div>
        ))}

        {items.map((m) => {
          const selected = selectedIds.includes(m.id);
          return (
            <button
              key={m.id}
              type="button"
              onClick={() => onItemClick(m)}
              onDoubleClick={onItemDoubleClick ? () => onItemDoubleClick(m) : undefined}
              title={m.title}
              aria-pressed={selected}
              className={`group relative aspect-square rounded-lg overflow-hidden bg-gray-100 border-2 focus:outline-none focus-visible:ring-2 focus-visible:ring-blue-500 ${
                selected
                  ? 'border-blue-600 shadow-md'
                  : activeId === m.id
                    ? 'border-gray-400'
                    : 'border-transparent hover:border-gray-300'
              }`}
            >
              {isImage(m) ? (
                <img src={thumbUrl(m)} alt={m.altText ?? ''} loading="lazy" className="h-full w-full object-cover" />
              ) : (
                <span className="flex h-full flex-col items-center justify-center gap-1 p-2 text-gray-500">
                  <span className="text-2xl" aria-hidden>
                    📄
                  </span>
                  <span className="text-[11px] break-all line-clamp-3">{m.title}</span>
                </span>
              )}
              {selected && (
                <span className="absolute top-1 right-1 h-5 w-5 rounded-full bg-blue-600 text-white text-xs flex items-center justify-center shadow">
                  ✓
                </span>
              )}
            </button>
          );
        })}
      </div>

      {isLoading && <p className="text-sm text-gray-400 py-8 text-center">{t('common.loading')}</p>}
      {isError && <p className="text-sm text-red-600 py-8 text-center">{t('media.loadError')}</p>}
      {!isLoading && !isError && items.length === 0 && uploads.length === 0 && (
        <p className="text-sm text-gray-500 py-12 text-center">
          {filter.q || filter.type || filter.month ? t('media.noResults') : t('media.emptyDrop')}
        </p>
      )}

      {items.length > 0 && (
        <div className="flex flex-col items-center gap-2 pt-4 text-xs text-gray-500">
          <span>{t('media.showing', { count: items.length, total })}</span>
          {hasNextPage && (
            <button
              type="button"
              onClick={() => fetchNextPage()}
              disabled={isFetchingNextPage}
              className="px-3 py-1.5 rounded-lg border border-gray-300 text-gray-700 hover:border-blue-400 disabled:opacity-50"
            >
              {isFetchingNextPage ? t('common.loading') : t('media.loadMore')}
            </button>
          )}
        </div>
      )}
    </div>
  );
}
