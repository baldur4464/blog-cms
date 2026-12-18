import { useQuery } from '@tanstack/react-query';
import { apiClient } from './client';

// ADR-026 Kapitel 6: Einrichtungsassistent.

export interface SetupStatus {
  /** true, solange es keinen Benutzer gibt. */
  required: boolean;
  /** SITE_PUBLIC_URL, null wenn nicht gesetzt. */
  publicUrl: string | null;
}

export interface SetupRequest {
  token: string;
  username: string;
  email: string;
  password: string;
  siteTitle: string;
  tagline: string;
  adminLocale: string;
}

export const setupApi = {
  status: () => apiClient.get<SetupStatus>('/setup/v1/status').then((r) => r.data),
  complete: (data: SetupRequest) =>
    apiClient.post<{ accessToken: string }>('/setup/v1', data).then((r) => r.data),
};

/** Status nur einmal je Seitenaufruf laden; ändert sich nur durch die Einrichtung selbst. */
export function useSetupStatus() {
  return useQuery({ queryKey: ['setup-status'], queryFn: setupApi.status, staleTime: Infinity, retry: false });
}
