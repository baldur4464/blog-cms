import { apiClient } from './client';

// ADR-024: SEO-Einstellungen der Website.

export interface SeoSettings {
  /** Titel-Vorlage je Sprache, muss %s enthalten; leer = „%s · Site-Titel". */
  titleTemplate: Record<string, string>;
  defaultOgImageId: string | null;
  indexingEnabled: boolean;
  feedFullContent: boolean;
  robotsExtra: string | null;
}

export const seoApi = {
  getSettings: () => apiClient.get<SeoSettings>('/admin/v1/seo/settings').then((r) => r.data),

  updateSettings: (settings: SeoSettings) =>
    apiClient.put<SeoSettings>('/admin/v1/seo/settings', settings).then((r) => r.data),
};
