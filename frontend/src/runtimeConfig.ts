/**
 * Laufzeit-Konfiguration aus /admin/config.js (ADR-026 Kapitel 3). Fertige Images kennen
 * API- und Website-Adresse nicht beim Build; das Backend bzw. das Admin-Image liefert sie.
 * VITE_API_URL / VITE_SITE_URL bleiben als Fallback für eigene Builds.
 */
interface RuntimeConfig {
  /** Origin der API; leer = gleiche Origin. */
  apiUrl?: string;
  /** Adresse der Website (aktives Theme). */
  siteUrl?: string;
}

declare global {
  interface Window {
    __BLOG_CMS_CONFIG__?: RuntimeConfig;
  }
}

const runtime: RuntimeConfig = window.__BLOG_CMS_CONFIG__ ?? {};

export const API_URL: string = (runtime.apiUrl || import.meta.env.VITE_API_URL || '').replace(/\/$/, '');

export const SITE_URL: string =
  runtime.siteUrl || import.meta.env.VITE_SITE_URL || (import.meta.env.DEV ? 'http://localhost:8080/' : '/');
