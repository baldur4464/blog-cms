import { useState, useId } from 'react';
import { useTranslation } from 'react-i18next';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { siteApi, type SiteSettings } from '../api/site';
import { errorMessageOf, fieldErrorsOf } from '../api/pages';
import { useAuth } from '../auth/useAuth';
import MediaSelect from '../components/MediaSelect';
import { useToast } from '../components/useToast';
import { DEFAULT_LOCALE, SUPPORTED_LOCALES } from '../i18n';
import SeoSettingsSection from './SeoSettingsForm';

const inputClass =
  'w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 disabled:bg-gray-50 disabled:text-gray-500';

/** Site-Einstellungen (ADR-022 Kapitel 7): Titel & Tagline je Sprache, Logo aus der Mediathek. */
export default function SettingsPage() {
  const { t } = useTranslation();
  const { user } = useAuth();
  const { data } = useQuery({ queryKey: ['site-settings'], queryFn: siteApi.getSettings });

  return (
    <div className="p-8 max-w-3xl">
      <h1 className="text-xl font-semibold text-gray-900 mb-2">{t('settings.title')}</h1>
      <p className="text-sm text-gray-500 mb-6">{t('settings.hint')}</p>
      {data ? <SettingsForm initial={data} /> : <p className="text-sm text-gray-500">{t('common.loading')}</p>}
      <SeoSettingsSection canEdit={user?.role === 'ADMIN'} />
    </div>
  );
}

function SettingsForm({ initial }: { initial: SiteSettings }) {
  const { t } = useTranslation();
  const fid = useId();
  const { user } = useAuth();
  const { showToast } = useToast();
  const queryClient = useQueryClient();
  const canEdit = user?.role === 'ADMIN';

  const [settings, setSettings] = useState<SiteSettings>(initial);
  const [locale, setLocale] = useState<string>(DEFAULT_LOCALE);
  const [dirty, setDirty] = useState(false);
  const [errors, setErrors] = useState<Map<string, string>>(new Map());

  const saveMutation = useMutation({
    mutationFn: () => siteApi.updateSettings(settings),
    onSuccess: (saved) => {
      queryClient.setQueryData(['site-settings'], saved);
      setSettings(saved);
      setDirty(false);
      setErrors(new Map());
      showToast(t('settings.saved'));
    },
    onError: (err) => {
      const fieldErrors = fieldErrorsOf(err);
      setErrors(new Map(fieldErrors.map((f) => [f.field, f.message])));
      // Zum ersten fehlerhaften Sprach-Tab springen
      const firstLocale = fieldErrors.map((f) => f.field.split('.')[1]).find((l) => SUPPORTED_LOCALES.includes(l as never));
      if (firstLocale) setLocale(firstLocale);
      showToast(errorMessageOf(err) ?? t('settings.saveError'), 'error');
    },
  });

  const update = (patch: Partial<SiteSettings>) => {
    setSettings((s) => ({ ...s, ...patch }));
    setDirty(true);
  };

  const setTranslation = (field: 'title' | 'tagline', value: string) =>
    update({ [field]: { ...settings[field], [locale]: value } });

  const localeHasError = (loc: string) =>
    errors.has(`title.${loc}`) || errors.has(`tagline.${loc}`);

  return (
    <div className="space-y-6">
      {!canEdit && (
        <p className="text-sm bg-amber-50 border border-amber-200 text-amber-800 rounded-lg px-4 py-3">
          {t('settings.readOnly')}
        </p>
      )}

      <section className="bg-white border border-gray-200 rounded-xl p-5">
        <h2 className="text-sm font-semibold text-gray-700 mb-4">{t('settings.identity')}</h2>

        <div className="flex gap-1 border-b border-gray-200 mb-4">
          {SUPPORTED_LOCALES.map((loc) => (
            <button
              key={loc}
              type="button"
              onClick={() => setLocale(loc)}
              className={`px-4 py-2 text-sm -mb-px border-b-2 ${
                loc === locale
                  ? 'border-blue-600 text-blue-700 font-medium'
                  : 'border-transparent text-gray-500 hover:text-gray-700'
              } ${localeHasError(loc) ? 'text-red-600' : ''}`}
            >
              {loc.toUpperCase()}
              {loc === DEFAULT_LOCALE && <span className="ml-1 text-xs text-gray-400">({t('settings.default')})</span>}
            </button>
          ))}
        </div>

        <div className="space-y-4">
          <div>
            <label htmlFor={`${fid}-title`} className="block text-sm font-medium text-gray-700 mb-1">
              {t('settings.siteTitle')}
              {locale === DEFAULT_LOCALE ? ' *' : ` (${t('settings.optionalFallback')})`}
            </label>
            <input
              id={`${fid}-title`}
              type="text"
              value={settings.title[locale] ?? ''}
              onChange={(e) => setTranslation('title', e.target.value)}
              maxLength={100}
              disabled={!canEdit}
              placeholder={locale === DEFAULT_LOCALE ? '' : settings.title[DEFAULT_LOCALE] ?? ''}
              className={inputClass}
            />
            {errors.get(`title.${locale}`) && <p className="text-xs text-red-600 mt-1">{errors.get(`title.${locale}`)}</p>}
          </div>
          <div>
            <label htmlFor={`${fid}-tagline`} className="block text-sm font-medium text-gray-700 mb-1">{t('settings.tagline')}</label>
            <input
              id={`${fid}-tagline`}
              type="text"
              value={settings.tagline[locale] ?? ''}
              onChange={(e) => setTranslation('tagline', e.target.value)}
              maxLength={255}
              disabled={!canEdit}
              placeholder={locale === DEFAULT_LOCALE ? '' : settings.tagline[DEFAULT_LOCALE] ?? ''}
              className={inputClass}
            />
            <p className="text-xs text-gray-400 mt-1">{t('settings.taglineHint')}</p>
            {errors.get(`tagline.${locale}`) && (
              <p className="text-xs text-red-600 mt-1">{errors.get(`tagline.${locale}`)}</p>
            )}
          </div>
        </div>
      </section>

      <section className="bg-white border border-gray-200 rounded-xl p-5">
        <h2 className="text-sm font-semibold text-gray-700 mb-1">{t('settings.logo')}</h2>
        <p className="text-xs text-gray-400 mb-3">{t('settings.logoHint')}</p>
        <fieldset disabled={!canEdit} className="disabled:opacity-60">
          <MediaSelect
            value={settings.logoMediaId ? [settings.logoMediaId] : []}
            onChange={(ids) => update({ logoMediaId: ids[0] ?? null })}
            dialogTitle={t('settings.chooseLogo')}
          />
        </fieldset>
        {errors.get('logoMediaId') && <p className="text-xs text-red-600 mt-1">{errors.get('logoMediaId')}</p>}
      </section>

      {canEdit && (
        <div className="flex justify-end">
          <button
            onClick={() => saveMutation.mutate()}
            disabled={!dirty || saveMutation.isPending}
            className="bg-blue-600 hover:bg-blue-700 disabled:opacity-40 text-white text-sm font-medium px-4 py-2 rounded-lg"
          >
            {saveMutation.isPending ? t('common.saving') : t('common.save')}
          </button>
        </div>
      )}
    </div>
  );
}
