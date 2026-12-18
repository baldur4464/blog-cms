import { type FormEvent, useMemo, useState, useId } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  errorMessageOf,
  fieldErrorsOf,
  pagesApi,
  type PageDetail,
  type PageInput,
  type PageSection,
  type PageStatus,
  type SectionTypeSchema,
} from '../api/pages';
import { useToast } from '../components/useToast';
import SeoPanel from '../components/SeoPanel';
import SlugRedirects from '../components/SlugRedirects';
import { emptySeo, seoPayload, type SeoValue } from '../components/seoValue';
import { SUPPORTED_LOCALES } from '../i18n';
import { ObjectFields } from './SectionFields';
import { PAGE_STATUS_COLORS, defaultData, move } from './sectionUtils';

const TRANSITIONS: Record<PageStatus, PageStatus[]> = {
  DRAFT: ['PUBLISHED', 'ARCHIVED'],
  PUBLISHED: ['DRAFT', 'ARCHIVED'],
  ARCHIVED: ['DRAFT'],
};

const inputClass =
  'w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500';

/** Lädt Seite bzw. Quellseite und montiert den Editor erst danach – der Editor übernimmt sie als Anfangszustand. */
export default function PageFormPage() {
  const { id } = useParams<{ id: string }>();
  const [searchParams] = useSearchParams();
  const translationOf = searchParams.get('translationOf') ?? undefined;
  const { t } = useTranslation();

  const { data: page } = useQuery({
    queryKey: ['page', id],
    queryFn: () => pagesApi.get(id!),
    enabled: !!id,
  });

  // Neue Sprachversion: Inhalte der Quellseite als Ausgangspunkt übernehmen
  const { data: source } = useQuery({
    queryKey: ['page', translationOf],
    queryFn: () => pagesApi.get(translationOf!),
    enabled: !id && !!translationOf,
  });

  if ((id && !page) || (!id && translationOf && !source)) {
    return <div className="p-8 text-gray-500 text-sm">{t('common.loading')}</div>;
  }
  return (
    <PageEditor
      key={id ?? `new-${translationOf ?? ''}-${searchParams.get('locale') ?? ''}`}
      page={page}
      source={source}
      translationOf={translationOf}
      initialLocale={searchParams.get('locale') ?? undefined}
    />
  );
}

interface EditorProps {
  /** Bestehende Seite (Bearbeiten); aktualisiert sich nach Speichern/Statuswechsel. */
  page?: PageDetail;
  /** Quellseite beim Anlegen einer Übersetzung. */
  source?: PageDetail;
  translationOf?: string;
  initialLocale?: string;
}

function PageEditor({ page, source, translationOf, initialLocale }: EditorProps) {
  const id = page?.id;
  const isEdit = !!page;
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const { t, i18n } = useTranslation();
  const fid = useId();

  const initial = page ?? source;
  const [title, setTitle] = useState(initial?.title ?? '');
  const [slug, setSlug] = useState(page?.slug ?? '');
  // Vorschaubild und noindex gehören zur Sprachversion und werden nicht aus der Quelle übernommen
  const [seo, setSeo] = useState<SeoValue>(
    emptySeo(page ?? { seoTitle: source?.seoTitle, seoDescription: source?.seoDescription }),
  );
  const [locale, setLocale] = useState(initialLocale ?? i18n.resolvedLanguage ?? 'de');
  const [sections, setSections] = useState<PageSection[]>(initial?.sections ?? []);
  const [collapsed, setCollapsed] = useState<Set<string>>(new Set());
  const [newType, setNewType] = useState('');
  const [errors, setErrors] = useState<Map<string, string>>(new Map());
  const [error, setError] = useState('');

  const { data: sectionTypes = [] } = useQuery({
    queryKey: ['section-types'],
    queryFn: pagesApi.sectionTypes,
    staleTime: Infinity,
  });
  const schemaByType = useMemo(
    () => new Map<string, SectionTypeSchema>(sectionTypes.map((s) => [s.type, s])),
    [sectionTypes],
  );

  const anchors = sections.map((s) => s.anchor).filter((a): a is string => !!a);

  const onError = (err: unknown) => {
    const fields = fieldErrorsOf(err);
    setErrors(new Map(fields.map((f) => [f.field, f.message])));
    setError(errorMessageOf(err) ?? t('pageForm.saveError'));
    showToast(t('pageForm.saveError'), 'error');
  };

  const createMutation = useMutation({
    mutationFn: pagesApi.create,
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: ['pages'] });
      showToast(t('pageForm.created'));
      navigate(`/pages/${created.id}/edit`, { replace: true });
    },
    onError,
  });

  const updateMutation = useMutation({
    mutationFn: (data: PageInput) => pagesApi.update(id!, data),
    onSuccess: (saved) => {
      queryClient.invalidateQueries({ queryKey: ['pages'] });
      queryClient.setQueryData(['page', id], saved);
      queryClient.invalidateQueries({ queryKey: ['redirects', 'pages', id] });
      showToast(t('pageForm.saved'));
    },
    onError,
  });

  const statusMutation = useMutation({
    mutationFn: (status: PageStatus) => pagesApi.changeStatus(id!, status),
    onSuccess: (saved) => {
      queryClient.invalidateQueries({ queryKey: ['pages'] });
      queryClient.setQueryData(['page', id], saved);
      showToast(t('postForm.statusChanged', { status: t(`status.${saved.status}`) }));
    },
    onError: (err) => showToast(errorMessageOf(err) ?? t('postForm.statusError'), 'error'),
  });

  const homeMutation = useMutation({
    mutationFn: () => pagesApi.setHome(id!),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['pages'] });
      queryClient.invalidateQueries({ queryKey: ['page', id] });
      showToast(t('pages.homeSet'));
    },
    onError: () => showToast(t('pages.homeError'), 'error'),
  });

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setErrors(new Map());
    const base: PageInput = {
      title,
      ...seoPayload(seo),
      sections,
    };
    if (isEdit) {
      const slugChanged = slug.trim() !== '' && slug !== page?.slug;
      updateMutation.mutate({ ...base, slug: slugChanged ? slug : undefined });
    } else {
      createMutation.mutate({ ...base, slug: slug || undefined, locale, translationOf });
    }
  };

  const addSection = () => {
    const schema = schemaByType.get(newType);
    if (!schema) return;
    setSections((prev) => [...prev, { id: crypto.randomUUID(), type: schema.type, data: defaultData(schema.fields) }]);
    setNewType('');
  };

  const updateSection = (index: number, patch: Partial<PageSection>) =>
    setSections((prev) => prev.map((s, i) => (i === index ? { ...s, ...patch } : s)));

  const toggleCollapsed = (sectionId: string) =>
    setCollapsed((prev) => {
      const next = new Set(prev);
      if (next.has(sectionId)) next.delete(sectionId);
      else next.add(sectionId);
      return next;
    });

  const missingLocales = page
    ? SUPPORTED_LOCALES.filter((l) => !page.availableTranslations.some((tr) => tr.locale === l))
    : [];
  const isSaving = createMutation.isPending || updateMutation.isPending;
  const generalErrors = [...errors.entries()].filter(([p]) => !p.startsWith('sections['));

  return (
    <div className="p-8 max-w-4xl">
      <div className="flex items-center gap-4 mb-6 flex-wrap">
        <button onClick={() => navigate('/pages')} className="text-sm text-gray-500 hover:text-gray-700">
          {t('common.back')}
        </button>
        <h1 className="text-xl font-semibold text-gray-900">
          {isEdit ? t('pageForm.editTitle') : t('pageForm.newTitle')}
        </h1>
        {page && (
          <>
            <span className="text-xs px-2 py-0.5 bg-indigo-50 text-indigo-700 rounded-full uppercase font-semibold">
              {page.locale}
            </span>
            <span className={`text-xs px-2 py-0.5 rounded-full ${PAGE_STATUS_COLORS[page.status]}`}>
              {t(`status.${page.status}`)}
            </span>
            {page.home && (
              <span className="text-xs px-2 py-0.5 rounded-full bg-amber-100 text-amber-800">{t('pages.homeBadge')}</span>
            )}
          </>
        )}
      </div>

      {page && (
        <div className="mb-5 flex flex-wrap items-center gap-2 text-xs">
          <span className="text-gray-500">{t('pageForm.translations')}:</span>
          {page.availableTranslations.map((tr) => (
            <Link
              key={tr.id}
              to={`/pages/${tr.id}/edit`}
              className={`px-2 py-0.5 rounded border uppercase ${
                tr.id === page.id ? 'bg-blue-600 text-white border-blue-600' : 'border-gray-300 text-gray-600 hover:border-blue-400'
              }`}
              title={t(`status.${tr.status}`)}
            >
              {tr.locale}
            </Link>
          ))}
          {missingLocales.map((l) => (
            <Link
              key={l}
              to={`/pages/new?translationOf=${page.id}&locale=${l}`}
              className="px-2 py-0.5 rounded border border-dashed border-gray-300 text-gray-500 hover:border-blue-400"
            >
              + {l.toUpperCase()}
            </Link>
          ))}
        </div>
      )}

      {!isEdit && translationOf && (
        <div className="mb-4 p-3 bg-blue-50 text-blue-700 text-sm rounded-lg">{t('pageForm.translationHint')}</div>
      )}

      {error && (
        <div className="mb-4 p-3 bg-red-50 text-red-600 text-sm rounded-lg">
          <p>{error}</p>
          {generalErrors.length > 0 && (
            <ul className="list-disc ml-5 mt-1">
              {generalErrors.map(([p, msg]) => (
                <li key={p}>
                  <span className="font-mono">{p}</span>: {msg}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-5">
        <div className="bg-white border border-gray-200 rounded-xl p-5 space-y-4">
          <div>
            <label htmlFor={`${fid}-title`} className="block text-sm font-medium text-gray-700 mb-1">{t('postForm.fieldTitle')}</label>
            <input id={`${fid}-title`} type="text" value={title} onChange={(e) => setTitle(e.target.value)} required maxLength={200} className={inputClass} />
          </div>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label htmlFor={`${fid}-slug`} className="block text-sm font-medium text-gray-700 mb-1">{t('postForm.fieldSlug')}</label>
              <input
                id={`${fid}-slug`}
                type="text"
                value={slug}
                onChange={(e) => setSlug(e.target.value)}
                maxLength={270}
                placeholder={isEdit ? '' : t('pageForm.slugAuto')}
                className={`${inputClass} font-mono`}
              />
            </div>
            {!isEdit && (
              <div>
                <label htmlFor={`${fid}-locale`} className="block text-sm font-medium text-gray-700 mb-1">{t('postForm.fieldLanguage')}</label>
                <select id={`${fid}-locale`} value={locale} onChange={(e) => setLocale(e.target.value)} className={inputClass}>
                  {SUPPORTED_LOCALES.map((loc) => (
                    <option key={loc} value={loc}>
                      {loc.toUpperCase()}
                    </option>
                  ))}
                </select>
              </div>
            )}
          </div>
          <SeoPanel
            value={seo}
            onChange={(patch) => setSeo((s) => ({ ...s, ...patch }))}
            locale={page?.locale ?? locale}
            route={page?.home ? { key: 'home' } : { key: 'page', slug }}
            fallbackTitle={title}
            fallbackImageId={heroImageId(sections)}
            errors={errors}
          />
          {id && (
            <div className="mt-4">
              <SlugRedirects kind="pages" id={id} routeKey="page" />
            </div>
          )}
        </div>

        <div>
          <h2 className="text-sm font-semibold text-gray-700 mb-2">{t('pageForm.sections')}</h2>
          {sections.length === 0 && <p className="text-sm text-gray-400 mb-3">{t('pageForm.noSections')}</p>}
          <div className="space-y-3">
            {sections.map((section, i) => {
              const schema = schemaByType.get(section.type);
              const path = `sections[${i}]`;
              const sectionHasErrors = [...errors.keys()].some((p) => p.startsWith(`${path}.`) || p === path);
              const isCollapsed = collapsed.has(section.id);
              return (
                <div
                  key={section.id}
                  className={`bg-white border rounded-xl ${sectionHasErrors ? 'border-red-300' : 'border-gray-200'}`}
                >
                  <div className="flex items-center gap-3 px-4 py-2 border-b border-gray-100">
                    <button type="button" onClick={() => toggleCollapsed(section.id)} className="text-gray-400 w-4">
                      {isCollapsed ? '▸' : '▾'}
                    </button>
                    <span className="text-sm font-medium text-gray-800">
                      {t(`sections.types.${section.type}`, { defaultValue: section.type })}
                    </span>
                    <span className="text-gray-300">#</span>
                    <input
                      type="text"
                      value={section.anchor ?? ''}
                      onChange={(e) => updateSection(i, { anchor: e.target.value || null })}
                      placeholder={t('pageForm.anchor')}
                      aria-label={t('links.anchor')}
                      className="text-xs font-mono border border-gray-200 rounded px-2 py-1 w-36"
                    />
                    {errors.get(`${path}.anchor`) && <span className="text-xs text-red-600">{errors.get(`${path}.anchor`)}</span>}
                    <div className="ml-auto flex gap-2 text-sm">
                      <button type="button" disabled={i === 0} onClick={() => setSections(move(sections, i, -1))} className="text-gray-500 disabled:opacity-30" aria-label={t('common.moveUp')}>
                        ↑
                      </button>
                      <button
                        type="button"
                        disabled={i === sections.length - 1}
                        onClick={() => setSections(move(sections, i, 1))}
                        className="text-gray-500 disabled:opacity-30"
                        aria-label={t('common.moveDown')}
                      >
                        ↓
                      </button>
                      <button
                        type="button"
                        onClick={() => confirm(t('pageForm.confirmRemoveSection')) && setSections(sections.filter((_, j) => j !== i))}
                        className="text-xs text-red-500 hover:text-red-700"
                      >
                        {t('common.remove')}
                      </button>
                    </div>
                  </div>
                  {!isCollapsed && (
                    <div className="p-4">
                      {schema ? (
                        <ObjectFields
                          specs={schema.fields}
                          value={section.data}
                          onChange={(data) => updateSection(i, { data })}
                          path={`${path}.data`}
                          errors={errors}
                          anchors={anchors}
                        />
                      ) : (
                        <p className="text-sm text-red-600">{t('pageForm.unknownType', { type: section.type })}</p>
                      )}
                      {errors.get(`${path}.type`) && <p className="text-xs text-red-600 mt-2">{errors.get(`${path}.type`)}</p>}
                    </div>
                  )}
                </div>
              );
            })}
          </div>

          <div className="flex items-center gap-2 mt-3">
            <select aria-label={t('pageForm.sectionType')} value={newType} onChange={(e) => setNewType(e.target.value)} className="text-sm border border-gray-300 rounded-lg px-3 py-2 bg-white">
              <option value="">{t('pageForm.chooseSectionType')}</option>
              {sectionTypes.map((s) => (
                <option key={s.type} value={s.type}>
                  {t(`sections.types.${s.type}`, { defaultValue: s.type })}
                </option>
              ))}
            </select>
            <button
              type="button"
              onClick={addSection}
              disabled={!newType}
              className="text-sm px-3 py-2 rounded-lg border border-blue-600 text-blue-600 hover:bg-blue-50 disabled:opacity-40"
            >
              + {t('pageForm.addSection')}
            </button>
          </div>
        </div>

        <div className="flex items-center gap-3 pt-2 sticky bottom-0 bg-gray-50 py-3">
          <button
            type="submit"
            disabled={isSaving}
            className="bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium px-5 py-2 rounded-lg"
          >
            {isSaving ? t('common.saving') : t('common.save')}
          </button>

          {page && (
            <select
              aria-label={t('postForm.changeStatus')}
              value=""
              disabled={statusMutation.isPending}
              onChange={(e) => {
                const status = e.target.value as PageStatus;
                if (status) statusMutation.mutate(status);
              }}
              className="text-sm border border-gray-300 rounded-lg px-3 py-2"
            >
              <option value="">{t('postForm.statusPlaceholder', { status: t(`status.${page.status}`) })}</option>
              {TRANSITIONS[page.status].map((s) => (
                <option key={s} value={s}>
                  → {t(`status.${s}`)}
                </option>
              ))}
            </select>
          )}

          {page && !page.home && (
            <button type="button" onClick={() => homeMutation.mutate()} className="text-sm text-gray-600 hover:text-amber-700 px-2">
              {t('pages.setHome')}
            </button>
          )}

          <button type="button" onClick={() => navigate('/pages')} className="text-sm text-gray-500 hover:text-gray-700 px-3 py-2">
            {t('common.cancel')}
          </button>
        </div>
      </form>
    </div>
  );
}

/** Erstes Hero-Bild als Fallback für das Vorschaubild (ADR-024 Kapitel 4). */
function heroImageId(sections: PageSection[]): string | undefined {
  const hero = sections.find((s) => s.type === 'hero');
  const id = hero?.data?.imageMediaId;
  return typeof id === 'string' && id ? id : undefined;
}
