import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import { mediaApi, type MediaFilter, type MediaSort, type MediaTypeFilter } from '../api/media';

interface Props {
  value: MediaFilter;
  onChange: (filter: MediaFilter) => void;
  /** Typ fest vorgegeben (z. B. nur Bilder im Auswahl-Dialog) – Auswahl wird ausgeblendet. */
  fixedType?: MediaTypeFilter;
}

const SORTS: MediaSort[] = ['createdAt,desc', 'createdAt,asc', 'title,asc', 'size,desc'];
const selectClass =
  'border border-gray-300 rounded-lg px-2 py-1.5 text-sm bg-white focus:outline-none focus:ring-2 focus:ring-blue-500';

/** Suche, Typ-, Monats- und Sortierauswahl der Mediathek (ADR-021 Kapitel 5). */
export default function MediaFilters({ value, onChange, fixedType }: Props) {
  const { t, i18n } = useTranslation();
  const [q, setQ] = useState(value.q ?? '');

  const { data: months = [] } = useQuery({ queryKey: ['media', 'months'], queryFn: mediaApi.months });

  // Suche entprellt übernehmen
  useEffect(() => {
    if ((value.q ?? '') === q) return;
    const timer = setTimeout(() => onChange({ ...value, q: q || undefined }), 300);
    return () => clearTimeout(timer);
  }, [q, value, onChange]);

  const monthLabel = (m: string) => {
    const [y, mo] = m.split('-').map(Number);
    return new Date(Date.UTC(y, mo - 1, 1)).toLocaleDateString(i18n.resolvedLanguage, {
      month: 'long',
      year: 'numeric',
      timeZone: 'UTC',
    });
  };

  return (
    <div className="flex flex-wrap items-center gap-2">
      <input
        type="search"
        value={q}
        onChange={(e) => setQ(e.target.value)}
        placeholder={t('media.searchPlaceholder')}
        aria-label={t('media.search')}
        className="flex-1 min-w-40 border border-gray-300 rounded-lg px-3 py-1.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
      />
      {!fixedType && (
        <select
          value={value.type ?? ''}
          onChange={(e) => onChange({ ...value, type: (e.target.value || undefined) as MediaTypeFilter | undefined })}
          aria-label={t('media.filterType')}
          className={selectClass}
        >
          <option value="">{t('media.allTypes')}</option>
          <option value="image">{t('media.typeImage')}</option>
          <option value="document">{t('media.typeDocument')}</option>
        </select>
      )}
      <select
        value={value.month ?? ''}
        onChange={(e) => onChange({ ...value, month: e.target.value || undefined })}
        aria-label={t('media.filterMonth')}
        className={selectClass}
      >
        <option value="">{t('media.allMonths')}</option>
        {months.map((m) => (
          <option key={m} value={m}>
            {monthLabel(m)}
          </option>
        ))}
      </select>
      <select
        value={value.sort ?? 'createdAt,desc'}
        onChange={(e) => onChange({ ...value, sort: e.target.value as MediaSort })}
        aria-label={t('media.sort')}
        className={selectClass}
      >
        {SORTS.map((s) => (
          <option key={s} value={s}>
            {t(`media.sorts.${s.replace(',', '_')}`)}
          </option>
        ))}
      </select>
    </div>
  );
}
