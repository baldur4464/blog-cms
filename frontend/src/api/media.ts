import { apiClient } from './client';
import type { PageResponse } from './posts';

export interface MediaVariant {
  url: string;
  width: number;
  height: number;
  size: number;
}

export interface MediaResponse {
  id: string;
  filename: string;
  originalName: string;
  mimeType: string;
  size: number;
  url: string;
  title: string;
  altText: string | null;
  caption: string | null;
  description: string | null;
  width: number | null;
  height: number | null;
  /** Erzeugte Bildgrößen, z. B. thumbnail / medium / large (ADR-021 Kapitel 3). */
  variants: Record<string, MediaVariant>;
  uploadedBy: { id: string; username: string } | null;
  createdAt: string;
  updatedAt: string;
}

export type MediaTypeFilter = 'image' | 'document';
export type MediaSort = 'createdAt,desc' | 'createdAt,asc' | 'title,asc' | 'size,desc';

export interface MediaFilter {
  q?: string;
  type?: MediaTypeFilter;
  month?: string;
  sort?: MediaSort;
}

export interface MediaListParams extends MediaFilter {
  ids?: string[];
  page?: number;
  size?: number;
}

export interface UpdateMediaRequest {
  title?: string;
  altText?: string;
  caption?: string;
  description?: string;
}

export interface MediaUsage {
  /** SITE: installationsweite Einstellung (ADR-022), dann ohne id/title/locale. */
  type: 'POST' | 'PAGE' | 'SITE';
  id: string | null;
  title: string | null;
  locale: string | null;
  kind: 'COVER' | 'CONTENT' | 'SECTION' | 'LOGO' | 'OG_IMAGE' | 'DEFAULT_OG_IMAGE';
}

export const isImage = (m: MediaResponse) => m.mimeType.startsWith('image/');

/** Kleinstes passendes Vorschaubild, sonst das Original. */
export const thumbUrl = (m: MediaResponse) => m.variants?.thumbnail?.url ?? m.variants?.medium?.url ?? m.url;

/** Größere Vorschau für Detail-Ansichten. */
export const previewUrl = (m: MediaResponse) => m.variants?.medium?.url ?? m.url;

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export const ACCEPTED_FILES = 'image/jpeg,image/png,image/gif,image/webp,application/pdf';
export const ACCEPTED_IMAGES = 'image/jpeg,image/png,image/gif,image/webp';

export const mediaApi = {
  list: ({ ids, ...params }: MediaListParams = {}) =>
    apiClient
      .get<PageResponse<MediaResponse>>('/admin/v1/media', {
        params: { ...params, ids: ids?.length ? ids.join(',') : undefined },
      })
      .then((r) => r.data),

  months: () => apiClient.get<string[]>('/admin/v1/media/months').then((r) => r.data),

  get: (id: string) => apiClient.get<MediaResponse>(`/admin/v1/media/${id}`).then((r) => r.data),

  usages: (id: string) => apiClient.get<MediaUsage[]>(`/admin/v1/media/${id}/usages`).then((r) => r.data),

  upload: (file: File, onProgress?: (percent: number) => void) => {
    const form = new FormData();
    form.append('file', file);
    return apiClient
      .post<MediaResponse>('/admin/v1/media', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
        onUploadProgress: (e) => onProgress?.(e.total ? Math.round((e.loaded / e.total) * 100) : 0),
      })
      .then((r) => r.data);
  },

  update: (id: string, data: UpdateMediaRequest) =>
    apiClient.patch<MediaResponse>(`/admin/v1/media/${id}`, data).then((r) => r.data),

  delete: (id: string) => apiClient.delete(`/admin/v1/media/${id}`).then(() => undefined),

  regenerate: () => apiClient.post<{ processed: number }>('/admin/v1/media/regenerate').then((r) => r.data),
};
