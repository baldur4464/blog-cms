import { useTranslation } from 'react-i18next';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { redirectsApi, type RedirectKind } from '../api/redirects';
import { routePath, useSystemInfo, type RouteKey } from '../api/system';
import { useToast } from './useToast';

interface Props {
  kind: RedirectKind;
  id: string;
  /** Route-Muster der alten URLs. */
  routeKey: RouteKey;
  /** Nur Redirects dieser Sprache (Kategorien haben eine ID für alle Sprachen). */
  locale?: string;
}

/**
 * Alte URLs eines Inhalts, die per 301 auf die aktuelle weiterleiten (ADR-024 Kapitel 8).
 * Entstehen automatisch, wenn sich der Slug veröffentlichter Inhalte ändert; ohne
 * Einträge wird nichts angezeigt.
 */
export default function SlugRedirects({ kind, id, routeKey, locale }: Props) {
  const { t } = useTranslation();
  const { showToast } = useToast();
  const queryClient = useQueryClient();
  const { data: system } = useSystemInfo();
  const queryKey = ['redirects', kind, id];

  const { data = [] } = useQuery({ queryKey, queryFn: () => redirectsApi.list(kind, id) });
  const redirects = locale ? data.filter((r) => r.locale === locale) : data;

  const remove = useMutation({
    mutationFn: (redirectId: string) => redirectsApi.remove(kind, id, redirectId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey });
      showToast(t('redirects.deleted'));
    },
    onError: () => showToast(t('redirects.deleteError'), 'error'),
  });

  if (redirects.length === 0) {
    return null;
  }

  return (
    <div className="border border-gray-200 rounded-lg p-4">
      <h3 className="text-sm font-medium text-gray-700">{t('redirects.title')}</h3>
      <p className="text-xs text-gray-500 mt-1 mb-3">{t('redirects.hint')}</p>
      <ul className="divide-y divide-gray-100">
        {redirects.map((r) => (
          <li key={r.id} className="flex items-center justify-between gap-3 py-1.5">
            <span className="font-mono text-xs text-gray-700 truncate">
              {routePath(system?.routes, routeKey, r.locale, r.oldSlug)}
            </span>
            <button
              type="button"
              disabled={remove.isPending}
              onClick={() => confirm(t('redirects.confirmDelete', { slug: r.oldSlug })) && remove.mutate(r.id)}
              className="text-xs text-red-500 hover:text-red-700 disabled:opacity-50 shrink-0"
            >
              {t('common.delete')}
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}
