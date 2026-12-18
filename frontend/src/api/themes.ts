import { apiClient } from './client';

// ADR-023: installierte Themes (nur ADMIN, nur im Modus „themed").

export interface ThemeMenuLocation {
  key: string;
  label?: Record<string, string> | null;
}

export interface Theme {
  id: string;
  name: string;
  version: string;
  description: string | null;
  author: { name?: string | null; url?: string | null } | null;
  license: string | null;
  homepage: string | null;
  /** Wird aktuell ausgeliefert. */
  active: boolean;
  /** Mit dem CMS ausgeliefert, nicht löschbar. */
  bundled: boolean;
  /** Dateien vollständig vorhanden. */
  intact: boolean;
  /** Vorschaubild vorhanden. */
  screenshot: boolean;
  menuLocations: ThemeMenuLocation[];
  sectionTypes: string[];
  routes: Record<string, string>;
  installedAt: string;
  updatedAt: string;
}

export interface ThemeCompatibility {
  themeId: string;
  unsupportedSectionTypes: { type: string; pages: number }[];
  unusedMenuLocations: { location: string; items: number }[];
  compatible: boolean;
}

export const themesApi = {
  list: () => apiClient.get<Theme[]>('/admin/v1/themes').then((r) => r.data),

  upload: (file: File, force: boolean, onProgress?: (percent: number) => void) => {
    const form = new FormData();
    form.append('file', file);
    return apiClient
      .post<Theme>('/admin/v1/themes', form, {
        params: force ? { force: true } : undefined,
        headers: { 'Content-Type': 'multipart/form-data' },
        onUploadProgress: (e) => e.total && onProgress?.(Math.round((e.loaded / e.total) * 100)),
      })
      .then((r) => r.data);
  },

  activate: (id: string) => apiClient.put<Theme>('/admin/v1/themes/active', { id }).then((r) => r.data),

  compatibility: (id: string) =>
    apiClient.get<ThemeCompatibility>(`/admin/v1/themes/${id}/compatibility`).then((r) => r.data),

  remove: (id: string) => apiClient.delete(`/admin/v1/themes/${id}`),

  /** Vorschaubild als Blob – der Endpunkt erfordert den Access-Token. */
  screenshot: (id: string) =>
    apiClient.get<Blob>(`/admin/v1/themes/${id}/screenshot`, { responseType: 'blob' }).then((r) => r.data),
};

/** HTTP-Status eines Axios-Fehlers. */
export function statusOf(error: unknown): number | undefined {
  return (error as { response?: { status?: number } })?.response?.status;
}
