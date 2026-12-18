import { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { useTranslation } from 'react-i18next';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ACCEPTED_FILES,
  ACCEPTED_IMAGES,
  isImage,
  mediaApi,
  thumbUrl,
  type MediaFilter,
  type MediaResponse,
} from '../api/media';
import MediaDetails from './MediaDetails';
import MediaFilters from './MediaFilters';
import MediaGrid from './MediaGrid';
import { useMediaUpload } from './useMediaUpload';

export interface MediaLibraryDialogProps {
  title: string;
  submitLabel: string;
  /** {@code image}: nur Bilder auswählbar und hochladbar. */
  accept?: 'image' | 'any';
  multiple?: boolean;
  /** Vorausgewählte Medien (IDs, z. B. aus einem Sektionsfeld). */
  selectedIds?: string[];
  /** Vorausgewähltes Medium, z. B. nach Upload per Drag & Drop im Editor. */
  initial?: MediaResponse;
  /**
   * Editor-Modus: Alt-Text (Bild) bzw. Linktext (Datei) für diese Einfügung abfragen.
   * Der Alt-Text der Mediathek ist der Vorschlag (ADR-021 Kapitel 2).
   */
  insertText?: boolean;
  onSelect: (media: MediaResponse[], options: { text: string }) => void;
  onClose: () => void;
}

/**
 * Einheitlicher Auswahl-Dialog für Editor, Titelbild und Sektionen (ADR-021 Kapitel 9.2).
 *
 * Per Portal unter {@code <body>} gerendert, ohne eigenes {@code <form>}: Der Dialog wird oft
 * aus einem Formular heraus geöffnet (vgl. EditorDialog).
 */
export default function MediaLibraryDialog({
  title,
  submitLabel,
  accept = 'any',
  multiple = false,
  selectedIds = [],
  initial,
  insertText = false,
  onSelect,
  onClose,
}: MediaLibraryDialogProps) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const fileRef = useRef<HTMLInputElement>(null);
  const imagesOnly = accept === 'image';

  const [tab, setTab] = useState<'library' | 'upload'>('library');
  const [filter, setFilter] = useState<MediaFilter>(imagesOnly ? { type: 'image' } : {});
  // null = noch unverändert → Vorauswahl verwenden
  const [touchedSelection, setSelection] = useState<MediaResponse[] | null>(initial ? [initial] : null);
  const [touchedActive, setActive] = useState<MediaResponse | null>(initial ?? null);
  const [text, setText] = useState(initial ? suggestedText(initial) : '');
  const [saveAlt, setSaveAlt] = useState(initial ? !initial.altText : true);

  // Vorausgewählte IDs auflösen (unabhängig von Filter und Seite)
  const preselected = useQuery({
    queryKey: ['media', 'list', 'ids', selectedIds],
    queryFn: () => mediaApi.list({ ids: selectedIds, size: selectedIds.length }),
    enabled: selectedIds.length > 0 && !initial,
  });
  const preselectedItems = (() => {
    const byId = new Map((preselected.data?.content ?? []).map((m) => [m.id, m]));
    return selectedIds.map((id) => byId.get(id)).filter((m): m is MediaResponse => !!m);
  })();
  const selection = touchedSelection ?? preselectedItems;
  const active = touchedActive ?? (!multiple ? (selection[0] ?? null) : null);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose();
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  const choose = (m: MediaResponse) => {
    setActive(m);
    if (multiple) {
      setSelection((sel) => {
        const current = sel ?? preselectedItems;
        return current.some((s) => s.id === m.id) ? current.filter((s) => s.id !== m.id) : [...current, m];
      });
    } else {
      setSelection([m]);
      setText(suggestedText(m));
      setSaveAlt(!m.altText);
    }
  };

  const onUploaded = (m: MediaResponse) => {
    if (imagesOnly && !isImage(m)) return;
    if (multiple) {
      setActive(m);
      setSelection((sel) => [...(sel ?? preselectedItems), m]);
    } else {
      choose(m);
    }
  };
  const { items: uploads, upload, dismiss, busy } = useMediaUpload(onUploaded);

  const startUpload = (files: FileList) => {
    setTab('library');
    upload(files);
  };

  const single = !multiple ? selection[0] : undefined;

  const submit = (items = selection) => {
    if (!items.length) return;
    const m = items[0];
    const value = text.trim();
    // Alt-Text als Vorschlag in die Mediathek übernehmen (nur wenn gewünscht und geändert)
    if (insertText && !multiple && isImage(m) && saveAlt && value && value !== (m.altText ?? '')) {
      mediaApi
        .update(m.id, { altText: value })
        .then(() => queryClient.invalidateQueries({ queryKey: ['media'] }))
        .catch(() => undefined);
    }
    onSelect(items, { text: value });
  };

  return createPortal(
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-2 sm:p-4" onMouseDown={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onMouseDown={(e) => e.stopPropagation()}
        className="bg-white rounded-xl shadow-xl w-full max-w-6xl h-[92vh] sm:h-[85vh] flex flex-col"
      >
        {/* Kopf */}
        <div className="flex items-center justify-between gap-4 px-5 pt-3 border-b border-gray-200">
          <div className="flex items-end gap-5">
            <h2 className="font-semibold text-gray-900 pb-3">{title}</h2>
            <nav className="flex gap-1 text-sm" role="tablist">
              {(['upload', 'library'] as const).map((k) => (
                <button
                  key={k}
                  type="button"
                  role="tab"
                  aria-selected={tab === k}
                  onClick={() => setTab(k)}
                  className={`px-3 pb-2.5 border-b-2 -mb-px ${
                    tab === k ? 'border-blue-600 text-blue-700 font-medium' : 'border-transparent text-gray-500 hover:text-gray-700'
                  }`}
                >
                  {t(k === 'upload' ? 'media.tabUpload' : 'media.tabLibrary')}
                </button>
              ))}
            </nav>
          </div>
          <button type="button" onClick={onClose} className="pb-3 text-xl leading-none text-gray-400 hover:text-gray-600" aria-label={t('common.close')}>
            ×
          </button>
        </div>

        <input
          ref={fileRef}
          type="file"
          multiple
          accept={imagesOnly ? ACCEPTED_IMAGES : ACCEPTED_FILES}
          className="hidden"
          onChange={(e) => {
            if (e.target.files?.length) startUpload(e.target.files);
            e.target.value = '';
          }}
        />

        {/* Inhalt */}
        {tab === 'upload' ? (
          <UploadZone imagesOnly={imagesOnly} onPick={() => fileRef.current?.click()} onDrop={startUpload} />
        ) : (
          <div className="flex-1 min-h-0 flex">
            <div className="flex-1 min-w-0 flex flex-col">
              <div className="px-5 py-3 border-b border-gray-100">
                <MediaFilters value={filter} onChange={setFilter} fixedType={imagesOnly ? 'image' : undefined} />
              </div>
              <div className="flex-1 overflow-y-auto px-5 py-4">
                <MediaGrid
                  dense
                  filter={filter}
                  selectedIds={selection.map((m) => m.id)}
                  activeId={active?.id}
                  onItemClick={choose}
                  onItemDoubleClick={multiple ? undefined : (m) => submit([m])}
                  uploads={uploads}
                  onDismissUpload={dismiss}
                  onDropFiles={startUpload}
                />
              </div>
            </div>
            <aside className="hidden md:block w-72 shrink-0 overflow-y-auto border-l border-gray-200 bg-gray-50/60 p-4">
              {active ? (
                <MediaDetails
                  media={active}
                  fields={insertText ? ['title', 'caption'] : ['title', 'altText', 'caption']}
                  onDeleted={(id) => {
                    setActive(null);
                    setSelection((sel) => (sel ?? preselectedItems).filter((m) => m.id !== id));
                  }}
                />
              ) : (
                <p className="text-xs text-gray-400">{t('media.selectForDetails')}</p>
              )}
            </aside>
          </div>
        )}

        {/* Fuß */}
        <div className="border-t border-gray-200 px-5 py-3 flex flex-wrap items-end gap-3">
          <div className="flex-1 min-w-0">
            {insertText && single ? (
              <div className="max-w-xl">
                <label htmlFor="media-insert-text" className="block text-xs font-medium text-gray-600 mb-1">
                  {isImage(single) ? t('editor.altText') : t('editor.linkText')}
                </label>
                <input
                  id="media-insert-text"
                  value={text}
                  onChange={(e) => setText(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter') {
                      e.preventDefault();
                      submit();
                    }
                  }}
                  className="w-full border border-gray-300 rounded-lg px-3 py-1.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                />
                {isImage(single) && (
                  <label className="mt-1 flex items-center gap-1.5 text-[11px] text-gray-500">
                    <input type="checkbox" checked={saveAlt} onChange={(e) => setSaveAlt(e.target.checked)} />
                    {t('media.saveAltToLibrary')}
                  </label>
                )}
              </div>
            ) : (
              <SelectionStrip selection={selection} multiple={multiple} />
            )}
          </div>
          <div className="flex items-center gap-2">
            {busy && <span className="text-xs text-gray-400">{t('media.uploading')}</span>}
            <button type="button" onClick={onClose} className="text-sm text-gray-500 hover:text-gray-700 px-3 py-2">
              {t('common.cancel')}
            </button>
            <button
              type="button"
              disabled={!selection.length}
              onClick={() => submit()}
              className="bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium px-4 py-2 rounded-lg"
            >
              {submitLabel}
            </button>
          </div>
        </div>
      </div>
    </div>,
    document.body,
  );
}

/** Vorschlag für Alt-Text (Bild) bzw. Linktext (Datei). */
function suggestedText(m: MediaResponse) {
  return isImage(m) ? (m.altText ?? '') : m.title;
}

function UploadZone({ imagesOnly, onPick, onDrop }: { imagesOnly: boolean; onPick: () => void; onDrop: (files: FileList) => void }) {
  const { t } = useTranslation();
  const [over, setOver] = useState(false);
  return (
    <div className="flex-1 min-h-0 p-5">
      <div
        onDragOver={(e) => {
          e.preventDefault();
          setOver(true);
        }}
        onDragLeave={() => setOver(false)}
        onDrop={(e) => {
          e.preventDefault();
          setOver(false);
          if (e.dataTransfer.files.length) onDrop(e.dataTransfer.files);
        }}
        className={`h-full rounded-xl border-2 border-dashed flex flex-col items-center justify-center gap-3 text-center ${
          over ? 'border-blue-400 bg-blue-50' : 'border-gray-300'
        }`}
      >
        <p className="text-base text-gray-700">{t('media.dropFilesHere')}</p>
        <p className="text-xs text-gray-400">{t('media.or')}</p>
        <button
          type="button"
          onClick={onPick}
          className="px-4 py-2 rounded-lg border border-gray-300 text-sm text-gray-700 hover:border-blue-400"
        >
          {t('media.selectFiles')}
        </button>
        <p className="text-xs text-gray-500 mt-2">{imagesOnly ? t('media.uploadHintImages') : t('media.uploadHint')}</p>
      </div>
    </div>
  );
}

function SelectionStrip({ selection, multiple }: { selection: MediaResponse[]; multiple: boolean }) {
  const { t } = useTranslation();
  if (!selection.length) return <span className="text-xs text-gray-400">{t('media.nothingSelected')}</span>;
  return (
    <div className="flex items-center gap-2 min-w-0">
      {multiple && <span className="text-xs text-gray-600 shrink-0">{t('media.selectedCount', { count: selection.length })}</span>}
      <div className="flex gap-1 overflow-x-auto">
        {selection.map((m) =>
          isImage(m) ? (
            <img key={m.id} src={thumbUrl(m)} alt="" className="h-9 w-9 shrink-0 rounded object-cover border border-gray-200" />
          ) : (
            <span key={m.id} className="h-9 px-2 shrink-0 rounded border border-gray-200 text-[11px] text-gray-600 flex items-center">
              📄 {m.title}
            </span>
          ),
        )}
      </div>
    </div>
  );
}
