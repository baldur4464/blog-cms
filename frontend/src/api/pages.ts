import { apiClient } from './client';
import type { PageResponse } from './posts';

// ADR-020: Seiten (OnePager) aus Sektionen, Startseite.

export type PageStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';

export type LinkType = 'HOME' | 'PAGE' | 'BLOG' | 'CATEGORY' | 'URL' | 'ANCHOR' | 'NONE';

/** Sprachneutrales Link-Ziel (ADR-020 Kapitel 6). */
export interface LinkTarget {
  type: LinkType;
  pageGroupId?: string;
  categoryId?: string;
  url?: string;
  anchor?: string;
}

export type FieldKind =
  | 'TEXT'
  | 'MARKDOWN'
  | 'MEDIA'
  | 'MEDIA_LIST'
  | 'LINK'
  | 'ENUM'
  | 'INTEGER'
  | 'CATEGORY'
  | 'OBJECT'
  | 'LIST';

/** Feldbeschreibung aus GET /admin/v1/pages/section-types. */
export interface FieldSpec {
  name: string;
  kind: FieldKind;
  required: boolean;
  min?: number;
  max?: number;
  values?: string[];
  fields?: FieldSpec[];
}

export interface SectionTypeSchema {
  type: string;
  fields: FieldSpec[];
}

export type SectionData = Record<string, unknown>;

export interface PageSection {
  id: string;
  type: string;
  anchor?: string | null;
  data: SectionData;
}

export interface PageSummary {
  id: string;
  locale: string;
  translationGroupId: string;
  title: string;
  slug: string;
  status: PageStatus;
  home: boolean;
  publishedAt?: string;
  createdAt: string;
  updatedAt: string;
}

export interface PageTranslationRef {
  id: string;
  locale: string;
  slug: string;
  status: PageStatus;
}

export interface PageDetail extends PageSummary {
  seoTitle?: string | null;
  seoDescription?: string | null;
  ogImageMediaId?: string | null;
  noindex: boolean;
  sections: PageSection[];
  availableTranslations: PageTranslationRef[];
}

export interface PageInput {
  title: string;
  slug?: string;
  seoTitle?: string;
  seoDescription?: string;
  ogImageMediaId?: string;
  noindex?: boolean;
  sections: PageSection[];
}

export interface CreatePageInput extends PageInput {
  locale: string;
  translationOf?: string;
}

export interface HomePage {
  pageGroupId: string | null;
  pages: PageSummary[];
}

export const pagesApi = {
  list: (params?: { page?: number; size?: number; sort?: string; locale?: string; status?: PageStatus; q?: string }) =>
    apiClient.get<PageResponse<PageSummary>>('/admin/v1/pages', { params }).then((r) => r.data),

  get: (id: string) => apiClient.get<PageDetail>(`/admin/v1/pages/${id}`).then((r) => r.data),

  create: (data: CreatePageInput) =>
    apiClient.post<PageDetail>('/admin/v1/pages', data).then((r) => r.data),

  update: (id: string, data: PageInput) =>
    apiClient.put<PageDetail>(`/admin/v1/pages/${id}`, data).then((r) => r.data),

  changeStatus: (id: string, status: PageStatus) =>
    apiClient
      .post<PageDetail>(`/admin/v1/pages/${id}/status`, null, { params: { status } })
      .then((r) => r.data),

  delete: (id: string) => apiClient.delete(`/admin/v1/pages/${id}`).then(() => undefined),

  sectionTypes: () =>
    apiClient.get<SectionTypeSchema[]>('/admin/v1/pages/section-types').then((r) => r.data),

  getHome: () => apiClient.get<HomePage>('/admin/v1/site/home').then((r) => r.data),

  setHome: (pageId: string) =>
    apiClient.put<HomePage>('/admin/v1/site/home', { pageId }).then((r) => r.data),

  clearHome: () => apiClient.delete('/admin/v1/site/home').then(() => undefined),
};

/** Feldfehler aus einer 400-VALIDATION_FAILED-Antwort (ADR-015). */
export interface FieldError {
  field: string;
  code: string;
  message: string;
}

export function fieldErrorsOf(error: unknown): FieldError[] {
  const data = (error as { response?: { data?: { errors?: FieldError[] } } })?.response?.data;
  return data?.errors ?? [];
}

export function errorMessageOf(error: unknown): string | undefined {
  return (error as { response?: { data?: { message?: string } } })?.response?.data?.message;
}
