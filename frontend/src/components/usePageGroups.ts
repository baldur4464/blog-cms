import { useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import { pagesApi, type PageSummary } from '../api/pages';

export interface PageGroupOption {
  groupId: string;
  label: string;
  locales: string[];
}

/** Seiten als Translation-Groups – Menüs und Links zeigen sprachneutral auf die Gruppe (ADR-020). */
export function usePageGroups(): PageGroupOption[] {
  const { i18n } = useTranslation();
  const { data } = useQuery({
    queryKey: ['pages', 'groups'],
    queryFn: () => pagesApi.list({ page: 0, size: 200, sort: 'title,asc' }),
  });
  return useMemo(() => {
    const byGroup = new Map<string, PageSummary[]>();
    for (const p of data?.content ?? []) {
      byGroup.set(p.translationGroupId, [...(byGroup.get(p.translationGroupId) ?? []), p]);
    }
    const ui = i18n.resolvedLanguage ?? 'de';
    return [...byGroup.entries()]
      .map(([groupId, pages]) => {
        const preferred = pages.find((p) => p.locale === ui) ?? pages[0];
        return { groupId, label: preferred.title, locales: pages.map((p) => p.locale).sort() };
      })
      .sort((a, b) => a.label.localeCompare(b.label));
  }, [data, i18n.resolvedLanguage]);
}
