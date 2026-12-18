import { useState, useId } from 'react';
import { useTranslation } from 'react-i18next';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { errorMessageOf, fieldErrorsOf } from '../api/pages';
import { seoApi, type SeoSettings } from '../api/seo';
import { useSystemInfo } from '../api/system';
import MediaSelect from '../components/MediaSelect';
import { useToast } from '../components/useToast';
import { DEFAULT_LOCALE, SUPPORTED_LOCALES } from '../i18n';

const inputClass =
  'w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 disabled:bg-gray-50 disabled:text-gray-500';

/** SEO-Einstellungen der Website (ADR-024 Kapitel 9), unterhalb der Site-Einstellungen. */
export default function SeoSettingsSection({ canEdit }: { canEdit: boolean }) {
  const { t } = useTranslation();
  const { data } = useQuery({ queryKey: ['seo-settings'], queryFn: seoApi.getSettings });
  const { data: system } = useSystemInfo();

  return (
    <div className="mt-10">
      <h2 className="text-lg font-semibold text-gray-900 mb-1">{t('seoSettings.title')}</h2>
      <p className="text-sm text-gray-500 mb-4">{t('seoSettings.hint')}</p>
      {system && !system.publicUrl && (
        <p className="text-sm bg-amber-50 border border-amber-200 text-amber-800 rounded-lg px-4 py-3 mb-4">
          {t('seoSettings.publicUrlMissing')}
        </p>
      )}
      {system?.publicUrl && (
        <p className="text-xs text-gray-500 mb-4">
          {t('seoSettings.publicUrl')}: <span className="font-mono">{system.publicUrl}</span>
        </p>
      )}
      {data ? <SeoSettingsForm initial={data} canEdit={canEdit} /> : <p className="text-sm text-gray-500">{t('common.loading')}</p>}
    </div>
  );
}

function SeoSettingsForm({ initial, canEdit }: { initial: SeoSettings; canEdit: boolean }) {
  const { t } = useTranslation();
  const fid = useId();
  const { showToast } = useToast();
  const queryClient = useQueryClient();

  const [settings, setSettings] = useState<SeoSettings>(initial);
  const [dirty, setDirty] = useState(false);
  const [errors, setErrors] = useState<Map<string, string>>(new Map());

  const saveMutation = useMutation({
    mutationFn: () => seoApi.updateSettings(settings),
    onSuccess: (saved) => {
      queryClient.setQueryData(['seo-settings'], saved);
      setSettings(saved);
      setDirty(false);
      setErrors(new Map());
      showToast(t('settings.saved'));
    },
    onError: (err) => {
      setErrors(new Map(fieldErrorsOf(err).map((f) => [f.field, f.message])));
      showToast(errorMessageOf(err) ?? t('settings.saveError'), 'error');
    },
  });

  const update = (patch: Partial<SeoSettings>) => {
    setSettings((s) => ({ ...s, ...patch }));
    setDirty(true);
  };

  return (
    <fieldset disabled={!canEdit} className="space-y-6">
      <section className="bg-white border border-gray-200 rounded-xl p-5 space-y-4">
        <div>
          <h3 className="text-sm font-semibold text-gray-700">{t('seoSettings.titleTemplate')}</h3>
          <p className="text-xs text-gray-400 mt-0.5">{t('seoSettings.titleTemplateHint')}</p>
        </div>
        {SUPPORTED_LOCALES.map((loc) => (
          <div key={loc}>
            <label htmlFor={`${fid}-template-${loc}`} className="block text-xs font-medium text-gray-600 mb-1">
              <span className="sr-only">{t('seoSettings.titleTemplate')} </span>
              {loc.toUpperCase()}
              {loc === DEFAULT_LOCALE && <span className="ml-1 text-gray-400">({t('settings.default')})</span>}
            </label>
            <input
              id={`${fid}-template-${loc}`}
              type="text"
              value={settings.titleTemplate[loc] ?? ''}
              onChange={(e) => update({ titleTemplate: { ...settings.titleTemplate, [loc]: e.target.value } })}
              maxLength={255}
              placeholder={t('seoSettings.titleTemplatePlaceholder')}
              className={`${inputClass} font-mono`}
            />
            {errors.get(`titleTemplate.${loc}`) && (
              <p className="text-xs text-red-600 mt-1">{errors.get(`titleTemplate.${loc}`)}</p>
            )}
          </div>
        ))}
      </section>

      <section className="bg-white border border-gray-200 rounded-xl p-5">
        <h3 className="text-sm font-semibold text-gray-700 mb-1">{t('seoSettings.defaultImage')}</h3>
        <p className="text-xs text-gray-400 mb-3">{t('seoSettings.defaultImageHint')}</p>
        <MediaSelect
          wide
          value={settings.defaultOgImageId ? [settings.defaultOgImageId] : []}
          onChange={(ids) => update({ defaultOgImageId: ids[0] ?? null })}
          dialogTitle={t('seoSettings.defaultImage')}
        />
        {errors.get('defaultOgImageId') && (
          <p className="text-xs text-red-600 mt-1">{errors.get('defaultOgImageId')}</p>
        )}
      </section>

      <section className="bg-white border border-gray-200 rounded-xl p-5 space-y-4">
        <label className="flex items-start gap-2 text-sm text-gray-700">
          <input
            type="checkbox"
            checked={!settings.indexingEnabled}
            onChange={(e) => update({ indexingEnabled: !e.target.checked })}
            className="mt-0.5"
          />
          <span>
            {t('seoSettings.discourage')}
            <span className="block text-xs text-gray-400">{t('seoSettings.discourageHint')}</span>
          </span>
        </label>
        <label className="flex items-start gap-2 text-sm text-gray-700">
          <input
            type="checkbox"
            checked={settings.feedFullContent}
            onChange={(e) => update({ feedFullContent: e.target.checked })}
            className="mt-0.5"
          />
          <span>
            {t('seoSettings.feedFullContent')}
            <span className="block text-xs text-gray-400">{t('seoSettings.feedFullContentHint')}</span>
          </span>
        </label>
        <div>
          <label htmlFor={`${fid}-robots`} className="block text-sm font-medium text-gray-700 mb-1">{t('seoSettings.robotsExtra')}</label>
          <p className="text-xs text-gray-400 mb-2">{t('seoSettings.robotsExtraHint')}</p>
          <textarea
            id={`${fid}-robots`}
            value={settings.robotsExtra ?? ''}
            onChange={(e) => update({ robotsExtra: e.target.value })}
            maxLength={2000}
            rows={4}
            placeholder={'User-agent: GPTBot\nDisallow: /'}
            className={`${inputClass} font-mono`}
          />
          {errors.get('robotsExtra') && <p className="text-xs text-red-600 mt-1">{errors.get('robotsExtra')}</p>}
        </div>
      </section>

      {canEdit && (
        <div className="flex justify-end">
          <button
            type="button"
            onClick={() => saveMutation.mutate()}
            disabled={!dirty || saveMutation.isPending}
            className="bg-blue-600 hover:bg-blue-700 disabled:opacity-40 text-white text-sm font-medium px-4 py-2 rounded-lg"
          >
            {saveMutation.isPending ? t('common.saving') : t('common.save')}
          </button>
        </div>
      )}
    </fieldset>
  );
}
