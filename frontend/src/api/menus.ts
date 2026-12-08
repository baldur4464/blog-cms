import { apiClient } from './client';
import type { LinkTarget } from './pages';

// ADR-020 Kapitel 6–8: Menüs je Position.

export interface MenuConfig {
  locations: string[];
  maxDepth: number;
  maxItems: number;
}

export interface MenuItem {
  id?: string;
  labels: Record<string, string>;
  target: LinkTarget;
  openInNewTab?: boolean;
  children: MenuItem[];
}

export interface Menu {
  location: string;
  items: MenuItem[];
}

export const menusApi = {
  config: () => apiClient.get<MenuConfig>('/admin/v1/menus').then((r) => r.data),

  get: (location: string) => apiClient.get<Menu>(`/admin/v1/menus/${location}`).then((r) => r.data),

  replace: (location: string, items: MenuItem[]) =>
    apiClient.put<Menu>(`/admin/v1/menus/${location}`, { items }).then((r) => r.data),
};
