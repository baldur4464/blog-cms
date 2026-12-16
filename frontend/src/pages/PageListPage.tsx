import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { pagesApi, type PageStatus } from '../api/pages';
import { useToast } from '../components/useToast';
import { SUPPORTED_LOCALES } from '../i18n';
import { PAGE_STATUS_COLORS } from './sectionUtils';

/** Wie bei Posts: DRAFT/ARCHIVED werden gelöscht, PUBLISHED archiviert (ADR-020 Kapitel 3). */
function isHardDelete(status: PageStatus) {
  return status !== 'PUBLISHED';
}

export default function PageListPage() {
  const [page, setPage] = useState(0);
  const [locale, setLocale] = useState('');
  const [status, setStatus] = useState<PageStatus | ''>('');
  const [q, setQ] = useState('');
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const { t, i18n } = useTranslation();

  const { data, isLoading } = useQuery({
    queryKey: ['pages', page, locale, status, q],
    queryFn: () =>
      pagesApi.list({
        page,
        size: 20,
        sort: 'updatedAt,desc',
        locale: locale || undefined,
        status: status || undefined,
        q: q || undefined,
      }),
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['pages'] });
    queryClient.invalidateQueries({ queryKey: ['home'] });
  };

  const deleteMutation = useMutation({
    mutationFn: ({ id }: { id: string; status: PageStatus }) => pagesApi.delete(id),
    onSuccess: (_, { status }) => {
      invalidate();
      showToast(t(isHardDelete(status) ? 'pages.deleted' : 'pages.archived'));
    },
    onError: () => showToast(t('pages.deleteError'), 'error'),
  });

  const homeMutation = useMutation({
    mutationFn: pagesApi.setHome,
    onSuccess: () => {
      invalidate();
      showToast(t('pages.homeSet'));
    },
    onError: () => showToast(t('pages.homeError'), 'error'),
  });

  return (
    <div className="p-8">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-xl font-semibold text-gray-900">{t('pages.title')}</h1>
        <Link
          to="/pages/new"
          className="bg-blue-600 hover:bg-blue-700 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
        >
          {t('pages.new')}
        </Link>
      </div>

      <div className="flex items-center gap-3 mb-4">
        <select
          value={locale}
          onChange={(e) => {
            setLocale(e.target.value);
            setPage(0);
          }}
          className="text-sm border border-gray-300 rounded-lg px-3 py-2 bg-white"
          aria-label={t('posts.filterLocale')}
        >
          <option value="">{t('posts.filterAll')}</option>
          {SUPPORTED_LOCALES.map((loc) => (
            <option key={loc} value={loc}>
              {loc.toUpperCase()}
            </option>
          ))}
        </select>
        <select
          value={status}
          onChange={(e) => {
            setStatus(e.target.value as PageStatus | '');
            setPage(0);
          }}
          className="text-sm border border-gray-300 rounded-lg px-3 py-2 bg-white"
          aria-label={t('pages.filterStatus')}
        >
          <option value="">{t('pages.allStatuses')}</option>
          {(['DRAFT', 'PUBLISHED', 'ARCHIVED'] as PageStatus[]).map((s) => (
            <option key={s} value={s}>
              {t(`status.${s}`)}
            </option>
          ))}
        </select>
        <input
          type="search"
          defaultValue={q}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              setQ((e.target as HTMLInputElement).value);
              setPage(0);
            }
          }}
          onChange={(e) => {
            if (e.target.value === '') setQ('');
          }}
          placeholder={t('pages.search')}
          className="flex-1 max-w-sm text-sm border border-gray-300 rounded-lg px-3 py-2"
        />
      </div>

      <div className="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden">
        <table className="w-full text-sm">
          <thead className="bg-gray-50 border-b border-gray-200">
            <tr>
              <th className="text-left px-4 py-3 font-medium text-gray-600">{t('posts.colTitle')}</th>
              <th className="text-left px-4 py-3 font-medium text-gray-600">{t('pages.colSlug')}</th>
              <th className="text-left px-4 py-3 font-medium text-gray-600">{t('posts.colStatus')}</th>
              <th className="text-left px-4 py-3 font-medium text-gray-600">{t('pages.colUpdated')}</th>
              <th className="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-100">
            {isLoading && (
              <tr>
                <td colSpan={5} className="px-4 py-8 text-center text-gray-400">
                  {t('common.loading')}
                </td>
              </tr>
            )}
            {data?.content.map((p) => (
              <tr key={p.id} className="hover:bg-gray-50">
                <td className="px-4 py-3">
                  <div className="flex items-center gap-2">
                    <span className="text-[10px] font-semibold uppercase px-1.5 py-0.5 rounded bg-indigo-50 text-indigo-700 border border-indigo-100">
                      {p.locale}
                    </span>
                    <Link to={`/pages/${p.id}/edit`} className="font-medium text-gray-900 hover:text-blue-600">
                      {p.title}
                    </Link>
                    {p.home && (
                      <span className="text-[10px] font-semibold px-1.5 py-0.5 rounded bg-amber-100 text-amber-800">
                        {t('pages.homeBadge')}
                      </span>
                    )}
                  </div>
                </td>
                <td className="px-4 py-3 text-gray-500 font-mono text-xs">/{p.slug}</td>
                <td className="px-4 py-3">
                  <span className={`inline-block px-2 py-0.5 rounded-full text-xs font-medium ${PAGE_STATUS_COLORS[p.status]}`}>
                    {t(`status.${p.status}`)}
                  </span>
                </td>
                <td className="px-4 py-3 text-gray-500">{new Date(p.updatedAt).toLocaleDateString(i18n.language)}</td>
                <td className="px-4 py-3 text-right whitespace-nowrap space-x-3">
                  {!p.home && (
                    <button
                      onClick={() => homeMutation.mutate(p.id)}
                      className="text-xs text-gray-500 hover:text-amber-700"
                    >
                      {t('pages.setHome')}
                    </button>
                  )}
                  <button
                    onClick={() => {
                      const hard = isHardDelete(p.status);
                      const msg = t(hard ? 'pages.confirmDelete' : 'pages.confirmArchive') + (p.home ? `\n${t('pages.homeWarning')}` : '');
                      if (confirm(msg)) deleteMutation.mutate({ id: p.id, status: p.status });
                    }}
                    className="text-xs text-red-500 hover:text-red-700"
                  >
                    {t(isHardDelete(p.status) ? 'common.delete' : 'posts.archive')}
                  </button>
                </td>
              </tr>
            ))}
            {data?.content.length === 0 && (
              <tr>
                <td colSpan={5} className="px-4 py-8 text-center text-gray-400">
                  {t('pages.empty')}
                </td>
              </tr>
            )}
          </tbody>
        </table>

        {data && data.totalPages > 1 && (
          <div className="flex items-center justify-end gap-2 px-4 py-3 border-t border-gray-100">
            <button
              onClick={() => setPage((x) => x - 1)}
              disabled={page === 0}
              className="text-xs px-3 py-1.5 border border-gray-300 rounded-lg disabled:opacity-40"
            >
              {t('common.prev')}
            </button>
            <span className="text-xs px-3 py-1.5 text-gray-600">
              {page + 1} / {data.totalPages}
            </span>
            <button
              onClick={() => setPage((x) => x + 1)}
              disabled={page >= data.totalPages - 1}
              className="text-xs px-3 py-1.5 border border-gray-300 rounded-lg disabled:opacity-40"
            >
              {t('common.next')}
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
