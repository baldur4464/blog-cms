import { apiClient } from './client';

// ADR-024 Kapitel 8: alte Slugs, die per 301 auf die aktuelle URL zeigen.

export interface SlugRedirect {
  id: string;
  locale: string;
  oldSlug: string;
  createdAt: string;
}

/** Admin-Ressource mit Redirects: `/admin/v1/{kind}/{id}/redirects`. */
export type RedirectKind = 'posts' | 'pages' | 'categories';

export const redirectsApi = {
  list: (kind: RedirectKind, id: string) =>
    apiClient.get<SlugRedirect[]>(`/admin/v1/${kind}/${id}/redirects`).then((r) => r.data),

  remove: (kind: RedirectKind, id: string, redirectId: string) =>
    apiClient.delete(`/admin/v1/${kind}/${id}/redirects/${redirectId}`),
};
