import { useId } from 'react';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import { mediaApi, previewUrl } from '../api/media';
import { seoApi } from '../api/seo';
import { siteApi } from '../api/site';
import { routePath, siteBase, useSystemInfo, type RouteKey } from '../api/system';
import { useAuth } from '../auth/useAuth';
import { DEFAULT_LOCALE } from '../i18n';
import MediaSelect from './MediaSelect';
import type { SeoValue } from './seoValue';

/** Empfohlene Längen für Suchergebnisse (ADR-024 Kapitel 9). */
const TITLE_RECOMMENDED = 60;
const DESCRIPTION_RECOMMENDED = 160;

const inputClass =
  'w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500';

interface Props {
  value: SeoValue;
  onChange: (patch: Partial<SeoValue>) => void;
  locale: string;
  /** Route des Inhalts auf der Website, für die URL in der Vorschau. */
  route: { key: RouteKey; slug?: string };
  /** Fallbacks, wenn ein Feld leer bleibt. */
  fallbackTitle: string;
  fallbackDescription?: string;
  fallbackImageId?: string;
  errors?: Map<string, string>;
}

/**
 * Einklappbarer SEO-Bereich mit Snippet-Vorschau für Suchergebnis und Link-Vorschau
 * (ADR-024 Kapitel 9). Die Vorschau berücksichtigt Titel-Vorlage und Standard-Vorschaubild,
 * sofern die Einstellungen lesbar sind (EDITOR, ADMIN).
 */
export default function SeoPanel({
  value,
  onChange,
  locale,
  route,
  fallbackTitle,
  fallbackDescription,
  fallbackImageId,
  errors,
}: Props) {
  const { t } = useTranslation();
  const fid = useId();
  const { user } = useAuth();
  const canReadSettings = user?.role === 'ADMIN' || user?.role === 'EDITOR';

  const { data: seoSettings } = useQuery({
    queryKey: ['seo-settings'],
    queryFn: seoApi.getSettings,
    enabled: canReadSettings,
    retry: false,
  });
  const { data: siteSettings } = useQuery({
    queryKey: ['site-settings'],
    queryFn: siteApi.getSettings,
    enabled: canReadSettings,
    retry: false,
  });

  const siteTitle = siteSettings?.title[locale] ?? siteSettings?.title[DEFAULT_LOCALE] ?? 'blog-cms';
  const template =
    seoSettings?.titleTemplate[locale] ?? seoSettings?.titleTemplate[DEFAULT_LOCALE] ?? `%s · ${siteTitle}`;
  const pageTitle = value.seoTitle.trim() || fallbackTitle.trim() || t('seo.untitled');
  const fullTitle = template.replace('%s', pageTitle);
  const description = value.seoDescription.trim() || fallbackDescription?.trim() || '';
  const imageId = value.ogImageMediaId || fallbackImageId || seoSettings?.defaultOgImageId || '';

  const { data: imageData } = useQuery({
    queryKey: ['media', 'list', 'ids', [imageId]],
    queryFn: () => mediaApi.list({ ids: [imageId], size: 1 }),
    enabled: !!imageId,
  });
  const image = imageData?.content[0];

  const { data: system } = useSystemInfo();
  const path = routePath(system?.routes, route.key, locale, route.slug || '…');
  const url = new URL(path.replace(/^\//, ''), siteBase(system));
  const indexingOff = seoSettings?.indexingEnabled === false;

  const counter = (length: number, recommended: number) => (
    <span className={`text-xs ${length > recommended ? 'text-amber-600' : 'text-gray-400'}`}>
      {t('seo.counter', { count: length, recommended })}
    </span>
  );

  return (
    <details className="border border-gray-200 rounded-xl bg-white">
      <summary className="cursor-pointer px-4 py-3 text-sm font-medium text-gray-700 select-none">
        {t('seo.panel')}
        {value.noindex && (
          <span className="ml-2 text-xs px-2 py-0.5 rounded-full bg-amber-50 text-amber-700">{t('seo.noindexBadge')}</span>
        )}
      </summary>

      <div className="px-4 pb-4 grid gap-6 md:grid-cols-2">
        <div className="space-y-4">
          <div>
            <div className="flex justify-between items-baseline mb-1">
              <label htmlFor={`${fid}-title`} className="block text-xs font-medium text-gray-600">{t('seo.title')}</label>
              {counter(pageTitle.length, TITLE_RECOMMENDED)}
            </div>
            <input
              id={`${fid}-title`}
              type="text"
              value={value.seoTitle}
              onChange={(e) => onChange({ seoTitle: e.target.value })}
              maxLength={255}
              placeholder={fallbackTitle}
              className={inputClass}
            />
            {errors?.get('seoTitle') && <p className="text-xs text-red-600 mt-1">{errors.get('seoTitle')}</p>}
          </div>

          <div>
            <div className="flex justify-between items-baseline mb-1">
              <label htmlFor={`${fid}-description`} className="block text-xs font-medium text-gray-600">{t('seo.description')}</label>
              {counter(description.length, DESCRIPTION_RECOMMENDED)}
            </div>
            <textarea
              id={`${fid}-description`}
              value={value.seoDescription}
              onChange={(e) => onChange({ seoDescription: e.target.value })}
              maxLength={500}
              rows={3}
              placeholder={fallbackDescription}
              className={inputClass}
            />
            {errors?.get('seoDescription') && (
              <p className="text-xs text-red-600 mt-1">{errors.get('seoDescription')}</p>
            )}
          </div>

          <div role="group" aria-labelledby={`${fid}-image`}>
            <span id={`${fid}-image`} className="block text-xs font-medium text-gray-600 mb-1">{t('seo.image')}</span>
            <p className="text-xs text-gray-400 mb-2">{t('seo.imageHint')}</p>
            <MediaSelect
              wide
              value={value.ogImageMediaId ? [value.ogImageMediaId] : []}
              onChange={(ids) => onChange({ ogImageMediaId: ids[0] ?? '' })}
              dialogTitle={t('seo.image')}
            />
            {errors?.get('ogImageMediaId') && (
              <p className="text-xs text-red-600 mt-1">{errors.get('ogImageMediaId')}</p>
            )}
          </div>

          <label className="flex items-start gap-2 text-sm text-gray-700">
            <input
              type="checkbox"
              checked={value.noindex}
              onChange={(e) => onChange({ noindex: e.target.checked })}
              className="mt-0.5"
            />
            <span>
              {t('seo.noindex')}
              <span className="block text-xs text-gray-400">{t('seo.noindexHint')}</span>
            </span>
          </label>
        </div>

        <div className="space-y-4">
          {indexingOff && (
            <p className="text-xs bg-amber-50 border border-amber-200 text-amber-800 rounded-lg px-3 py-2">
              {t('seo.indexingOff')}
            </p>
          )}

          <div>
            <p className="text-xs font-medium text-gray-500 mb-1">{t('seo.searchPreview')}</p>
            <div className="border border-gray-200 rounded-lg p-3">
              <p className="text-xs text-gray-600 truncate">{url.host + safeDecode(url.pathname)}</p>
              <p className="text-[17px] leading-snug text-[#1a0dab] line-clamp-1">{fullTitle}</p>
              <p className="text-xs text-gray-600 line-clamp-2 mt-0.5">
                {description || <span className="italic text-gray-400">{t('seo.noDescription')}</span>}
              </p>
            </div>
          </div>

          <div>
            <p className="text-xs font-medium text-gray-500 mb-1">{t('seo.linkPreview')}</p>
            <div className="border border-gray-200 rounded-lg overflow-hidden">
              {image ? (
                <img src={previewUrl(image)} alt="" className="w-full aspect-[1.91/1] object-cover bg-gray-100" />
              ) : (
                <div className="w-full aspect-[1.91/1] bg-gray-100 flex items-center justify-center text-xs text-gray-400">
                  {t('seo.noImage')}
                </div>
              )}
              <div className="p-3 bg-gray-50">
                <p className="text-[11px] uppercase text-gray-500">{url.host}</p>
                <p className="text-sm font-semibold text-gray-900 line-clamp-1">{pageTitle}</p>
                {description && <p className="text-xs text-gray-600 line-clamp-1">{description}</p>}
              </div>
            </div>
          </div>
        </div>
      </div>
    </details>
  );
}

/** Pfad lesbar anzeigen (z. B. Umlaute im Slug). */
function safeDecode(path: string): string {
  try {
    return decodeURI(path);
  } catch {
    return path;
  }
}
