import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import type { LinkTarget, LinkType } from '../api/pages';
import { usePageGroups } from './usePageGroups';
import { categoriesApi } from '../api/categories';

const inputClass =
  'border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 bg-white';

interface Props {
  value: LinkTarget | undefined;
  onChange: (value: LinkTarget) => void;
  allowedTypes: LinkType[];
  /** Sprungmarken der aktuellen Seite (für Typ ANCHOR). */
  anchors?: string[];
}

export default function LinkTargetInput({ value, onChange, allowedTypes, anchors = [] }: Props) {
  const { t } = useTranslation();
  const pageGroups = usePageGroups();
  const { data: categories = [] } = useQuery({
    queryKey: ['categories-public'],
    queryFn: categoriesApi.listPublic,
  });

  const type = value?.type ?? allowedTypes[0];

  return (
    <div className="flex flex-wrap gap-2 items-center">
      <select
        value={type}
        onChange={(e) => onChange({ type: e.target.value as LinkType })}
        className={inputClass}
        aria-label={t('links.type')}
      >
        {allowedTypes.map((lt) => (
          <option key={lt} value={lt}>
            {t(`links.types.${lt}`)}
          </option>
        ))}
      </select>

      {type === 'PAGE' && (
        <>
          <select
            value={value?.pageGroupId ?? ''}
            onChange={(e) => onChange({ ...value, type, pageGroupId: e.target.value || undefined })}
            className={`${inputClass} min-w-48`}
            aria-label={t('links.page')}
          >
            <option value="">{t('links.choosePage')}</option>
            {pageGroups.map((g) => (
              <option key={g.groupId} value={g.groupId}>
                {g.label} ({g.locales.join(', ').toUpperCase()})
              </option>
            ))}
          </select>
          <input
            type="text"
            value={value?.anchor ?? ''}
            onChange={(e) => onChange({ ...value, type, anchor: e.target.value || undefined })}
            placeholder={t('links.anchorOptional')}
            aria-label={t('links.anchor')}
            className={`${inputClass} w-40 font-mono`}
          />
        </>
      )}

      {type === 'CATEGORY' && (
        <select
          value={value?.categoryId ?? ''}
          onChange={(e) => onChange({ type, categoryId: e.target.value || undefined })}
          className={`${inputClass} min-w-48`}
          aria-label={t('links.category')}
        >
          <option value="">{t('links.chooseCategory')}</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
      )}

      {type === 'URL' && (
        <input
          type="text"
          value={value?.url ?? ''}
          onChange={(e) => onChange({ type, url: e.target.value })}
          placeholder="https://…"
          aria-label={t('links.types.URL')}
          className={`${inputClass} flex-1 min-w-64`}
        />
      )}

      {type === 'ANCHOR' && (
        <select
          value={value?.anchor ?? ''}
          onChange={(e) => onChange({ type, anchor: e.target.value || undefined })}
          className={`${inputClass} min-w-40 font-mono`}
          aria-label={t('links.anchor')}
        >
          <option value="">{anchors.length ? t('links.chooseAnchor') : t('links.noAnchors')}</option>
          {anchors.map((a) => (
            <option key={a} value={a}>
              #{a}
            </option>
          ))}
        </select>
      )}
    </div>
  );
}
