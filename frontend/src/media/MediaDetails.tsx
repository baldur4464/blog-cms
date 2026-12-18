import { useId, useState } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  formatBytes,
  isImage,
  mediaApi,
  previewUrl,
  type MediaResponse,
  type MediaUsage,
  type UpdateMediaRequest,
} from '../api/media';
import { useToast } from '../components/useToast';

type Field = keyof UpdateMediaRequest;

interface Props {
  media: MediaResponse;
  /** Bearbeitbare Metadaten; im Editor-Dialog ohne Alt-Text (der wird dort je Einfügung abgefragt). */
  fields?: Field[];
  onDeleted?: (id: string) => void;
  onClose?: () => void;
}

const ALL_FIELDS: Field[] = ['title', 'altText', 'caption', 'description'];
const inputClass =
  'w-full border border-gray-300 rounded-lg px-2.5 py-1.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500';

/** Detail-Panel: Vorschau, Infos, Metadaten (speichern beim Verlassen des Feldes), Verwendung, Löschen (ADR-021 Kapitel 9). */
export default function MediaDetails({ media: initial, fields = ALL_FIELDS, onDeleted, onClose }: Props) {
  const { t, i18n } = useTranslation();
  const urlId = useId();
  const { showToast } = useToast();
  const queryClient = useQueryClient();

  // Aktueller Stand (z. B. nach Bearbeiten des Titels); die Listen-Daten dienen als Startwert
  const { data: media = initial } = useQuery({
    queryKey: ['media', 'detail', initial.id],
    queryFn: () => mediaApi.get(initial.id),
    initialData: initial,
    staleTime: 0,
  });

  const { data: usages } = useQuery({
    queryKey: ['media', media.id, 'usages'],
    queryFn: () => mediaApi.usages(media.id),
  });

  const remove = useMutation({
    mutationFn: () => mediaApi.delete(media.id),
    onSuccess: () => {
      queryClient.removeQueries({ queryKey: ['media', 'detail', media.id] });
      queryClient.removeQueries({ queryKey: ['media', media.id] });
      queryClient.invalidateQueries({ queryKey: ['media'] });
      showToast(t('media.deleted'));
      onDeleted?.(media.id);
    },
    onError: () => showToast(t('media.deleteError'), 'error'),
  });

  const confirmDelete = () => {
    const list = usages ?? [];
    const message = list.length
      ? `${t('media.confirmDeleteUsed', { count: list.length })}\n\n${list.map((u) => `• ${usageLabel(u, t)}`).join('\n')}`
      : t('media.confirmDelete');
    if (confirm(message)) remove.mutate();
  };

  const copyUrl = async () => {
    try {
      await navigator.clipboard.writeText(new URL(media.url, window.location.origin).toString());
      showToast(t('media.urlCopied'));
    } catch {
      showToast(t('media.copyFailed'), 'error');
    }
  };

  return (
    <div className="space-y-4 text-sm">
      <div className="flex items-start justify-between gap-2">
        <h2 className="font-semibold text-gray-900 break-all">{media.title}</h2>
        {onClose && (
          <button type="button" onClick={onClose} className="text-gray-400 hover:text-gray-600 text-lg leading-none" aria-label={t('common.close')}>
            ×
          </button>
        )}
      </div>

      {isImage(media) ? (
        <a href={media.url} target="_blank" rel="noreferrer" className="block">
          <img
            src={previewUrl(media)}
            alt={media.altText ?? ''}
            className="w-full max-h-56 object-contain rounded-lg bg-gray-100 border border-gray-200"
          />
        </a>
      ) : (
        <div className="h-28 rounded-lg bg-gray-100 border border-gray-200 flex items-center justify-center text-3xl" aria-hidden>
          📄
        </div>
      )}

      <dl className="grid grid-cols-[auto_1fr] gap-x-3 gap-y-0.5 text-xs text-gray-600">
        <dt className="text-gray-400">{t('media.file')}</dt>
        <dd className="break-all">{media.originalName}</dd>
        <dt className="text-gray-400">{t('media.type')}</dt>
        <dd>{media.mimeType}</dd>
        <dt className="text-gray-400">{t('media.size')}</dt>
        <dd>
          {formatBytes(media.size)}
          {media.width && media.height ? ` · ${media.width} × ${media.height} px` : ''}
        </dd>
        <dt className="text-gray-400">{t('media.uploadedAt')}</dt>
        <dd>
          {new Date(media.createdAt).toLocaleDateString(i18n.resolvedLanguage)}
          {media.uploadedBy ? ` · ${media.uploadedBy.username}` : ''}
        </dd>
      </dl>

      {/* key: Formular bei Wechsel des Mediums neu initialisieren */}
      <MetadataForm key={media.id} media={media} fields={fields} />

      <div>
        <label htmlFor={urlId} className="block text-xs font-medium text-gray-600 mb-1">{t('media.url')}</label>
        <div className="flex gap-1">
          <input id={urlId} readOnly value={media.url} className={`${inputClass} bg-gray-50 text-gray-600`} onFocus={(e) => e.target.select()} />
          <button
            type="button"
            onClick={copyUrl}
            className="shrink-0 px-2.5 rounded-lg border border-gray-300 text-xs text-gray-700 hover:border-blue-400"
          >
            {t('media.copy')}
          </button>
        </div>
      </div>

      <div>
        <p className="text-xs font-medium text-gray-600 mb-1">
          {t('media.usedIn')} {usages ? `(${usages.length})` : ''}
        </p>
        {usages === undefined ? (
          <p className="text-xs text-gray-400">{t('common.loading')}</p>
        ) : usages.length === 0 ? (
          <p className="text-xs text-gray-400">{t('media.notUsed')}</p>
        ) : (
          <ul className="space-y-0.5 text-xs">
            {usages.map((u) => (
              <li key={`${u.type}-${u.id}-${u.kind}`}>
                <Link
                  to={u.type === 'SITE' ? '/settings' : u.type === 'POST' ? `/posts/${u.id}/edit` : `/pages/${u.id}/edit`}
                  target="_blank"
                  className="text-blue-600 hover:text-blue-800"
                >
                  {u.type === 'SITE' ? t('settings.title') : u.title}
                </Link>{' '}
                <span className="text-gray-400">
                  · {t(`media.usageKind.${u.kind}`)}
                  {u.locale && ` · ${u.locale}`}
                </span>
              </li>
            ))}
          </ul>
        )}
      </div>

      <div className="flex items-center justify-between pt-2 border-t border-gray-100">
        <a href={media.url} target="_blank" rel="noreferrer" className="text-xs text-blue-600 hover:text-blue-800">
          {t('media.openOriginal')}
        </a>
        <button
          type="button"
          onClick={confirmDelete}
          disabled={remove.isPending}
          className="text-xs text-red-500 hover:text-red-700 disabled:opacity-50"
        >
          {t('media.deletePermanently')}
        </button>
      </div>
    </div>
  );
}

function usageLabel(u: MediaUsage, t: (key: string) => string) {
  if (u.type === 'SITE') return `${t('settings.title')} (${t(`media.usageKind.${u.kind}`)})`;
  return `${u.title} (${t(`media.usageKind.${u.kind}`)}, ${u.locale})`;
}

function MetadataForm({ media, fields }: { media: MediaResponse; fields: Field[] }) {
  const { t } = useTranslation();
  const { showToast } = useToast();
  const queryClient = useQueryClient();
  const initial = (f: Field) => (media[f] as string | null) ?? '';
  const [values, setValues] = useState<Record<Field, string>>(() => ({
    title: initial('title'),
    altText: initial('altText'),
    caption: initial('caption'),
    description: initial('description'),
  }));
  const [saved, setSaved] = useState(values);

  const save = useMutation({
    mutationFn: ({ field, value }: { field: Field; value: string }) => mediaApi.update(media.id, { [field]: value }),
    onSuccess: (updated, { field }) => {
      // Nur das gespeicherte Feld übernehmen – in anderen Feldern wird evtl. gerade getippt
      const value = (updated[field] as string | null) ?? '';
      setValues((v) => ({ ...v, [field]: value }));
      setSaved((v) => ({ ...v, [field]: value }));
      queryClient.setQueryData(['media', 'detail', updated.id], updated);
      queryClient.invalidateQueries({ queryKey: ['media', 'list'] });
      showToast(t('media.saved'));
    },
    onError: () => showToast(t('media.saveError'), 'error'),
  });

  const commit = (field: Field) => {
    if (values[field] === saved[field]) return;
    save.mutate({ field, value: values[field] });
  };

  const input = (field: Field, multiline = false) => {
    const common = {
      id: `media-${field}`,
      value: values[field],
      onChange: (e: { target: { value: string } }) => setValues((v) => ({ ...v, [field]: e.target.value })),
      onBlur: () => commit(field),
      className: inputClass,
    };
    return multiline ? (
      <textarea {...common} rows={field === 'description' ? 3 : 2} />
    ) : (
      <input
        {...common}
        onKeyDown={(e) => {
          if (e.key === 'Enter') {
            e.preventDefault();
            commit(field);
          }
        }}
      />
    );
  };

  if (!fields.length) return null;

  return (
    <div className="space-y-3">
      {fields.map((field) => {
        if (field === 'altText' && !isImage(media)) return null;
        return (
          <div key={field}>
            <label htmlFor={`media-${field}`} className="block text-xs font-medium text-gray-600 mb-1">
              {t(`media.fields.${field}`)}
            </label>
            {input(field, field === 'caption' || field === 'description')}
            {field === 'altText' && <p className="text-[11px] text-gray-500 mt-1">{t('media.altHint')}</p>}
          </div>
        );
      })}
    </div>
  );
}
