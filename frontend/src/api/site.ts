import { apiClient } from './client';

// ADR-022: Site-Titel, Tagline und Logo.

export interface SiteSettings {
  /** Übersetzungen je Sprache, z. B. { de: 'Mein Blog', en: 'My Blog' }. */
  title: Record<string, string>;
  tagline: Record<string, string>;
  logoMediaId: string | null;
}

export const siteApi = {
  getSettings: () => apiClient.get<SiteSettings>('/admin/v1/site/settings').then((r) => r.data),

  updateSettings: (settings: SiteSettings) =>
    apiClient.put<SiteSettings>('/admin/v1/site/settings', settings).then((r) => r.data),
};
