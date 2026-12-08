/** SEO-Felder eines Posts bzw. einer Seite (ADR-024 Kapitel 4). */
export interface SeoValue {
  seoTitle: string;
  seoDescription: string;
  ogImageMediaId: string;
  noindex: boolean;
}

export const emptySeo = (initial?: {
  seoTitle?: string | null;
  seoDescription?: string | null;
  ogImageMediaId?: string | null;
  noindex?: boolean;
}): SeoValue => ({
  seoTitle: initial?.seoTitle ?? '',
  seoDescription: initial?.seoDescription ?? '',
  ogImageMediaId: initial?.ogImageMediaId ?? '',
  noindex: initial?.noindex ?? false,
});

/** Felder für die API; leere Werte = Fallback im Backend. */
export const seoPayload = (v: SeoValue) => ({
  seoTitle: v.seoTitle.trim() || undefined,
  seoDescription: v.seoDescription.trim() || undefined,
  ogImageMediaId: v.ogImageMediaId || undefined,
  noindex: v.noindex,
});
