import { useQuery } from '@tanstack/react-query';
import { apiClient } from './client';

// ADR-023 Kapitel 8: Betriebsart der Installation.

/**
 * Adresse der Website (aktives Theme). Im Betrieb liegt sie auf derselben Origin unter „/";
 * im Dev-Server läuft nur der Admin, die Website liefert das Backend aus.
 */
export const SITE_URL: string =
  import.meta.env.VITE_SITE_URL ?? (import.meta.env.DEV ? 'http://localhost:8080/' : '/');

export interface SystemInfo {
  siteMode: 'themed' | 'headless';
  version: string;
}

export const systemApi = {
  get: () => apiClient.get<SystemInfo>('/admin/v1/system').then((r) => r.data),
};

/** Systeminfo; ändert sich nur mit einem Neustart des Backends. */
export function useSystemInfo(enabled = true) {
  return useQuery({ queryKey: ['system'], queryFn: systemApi.get, staleTime: Infinity, enabled });
}
