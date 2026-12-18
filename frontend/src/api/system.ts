import { useQuery } from '@tanstack/react-query';
import { apiClient } from './client';
import { SITE_URL } from '../runtimeConfig';

/** Adresse der Website (aktives Theme), aus der Laufzeit-Konfiguration. */
export { SITE_URL };

// ADR-023 Kapitel 8: Betriebsart der Installation.

export interface SystemInfo {
  siteMode: 'themed' | 'headless';
  version: string;
  /** Öffentliche Basis-URL der Website (app.site.public-url), null wenn nicht konfiguriert (ADR-024). */
  publicUrl: string | null;
  /** Gültige Routen-Muster der Website, z. B. { post: '/{locale}/blog/{slug}' }. */
  routes: Record<string, string>;
  /** Neuere Release-Version, null wenn keine bekannt oder der Update-Check aus ist (ADR-025 Kapitel 8). */
  latestVersion: string | null;
  /** Release-Notes zu latestVersion. */
  releaseUrl: string | null;
}

export type RouteKey = 'home' | 'page' | 'blog' | 'post' | 'category';

/** Schema aus ADR-020 Kapitel 10, solange die Systeminfo nicht geladen ist. */
const DEFAULT_ROUTES: Record<RouteKey, string> = {
  home: '/{locale}/',
  page: '/{locale}/{slug}',
  blog: '/{locale}/blog',
  post: '/{locale}/blog/{slug}',
  category: '/{locale}/category/{slug}',
};

/** Pfad einer Route der Website, z. B. /de/blog/mein-post (ADR-024 Kapitel 3). */
export function routePath(
  routes: Record<string, string> | undefined,
  key: RouteKey,
  locale: string,
  slug = '',
): string {
  const pattern = routes?.[key] ?? DEFAULT_ROUTES[key];
  return pattern.replace('{locale}', locale).replace('{slug}', encodeURIComponent(slug));
}

/** Basis der Website-URLs: public-url, sonst SITE_URL relativ zum Admin. */
export function siteBase(info: SystemInfo | undefined): URL {
  return new URL(info?.publicUrl ? `${info.publicUrl}/` : SITE_URL, window.location.origin);
}

export const systemApi = {
  get: () => apiClient.get<SystemInfo>('/admin/v1/system').then((r) => r.data),
};

/** Systeminfo; ändert sich nur mit einem Neustart des Backends. */
export function useSystemInfo(enabled = true) {
  return useQuery({ queryKey: ['system'], queryFn: systemApi.get, staleTime: Infinity, enabled });
}
