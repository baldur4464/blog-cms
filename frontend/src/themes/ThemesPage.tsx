import { useEffect, useMemo, useRef, useState, type DragEvent, type ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { themesApi, statusOf, type Theme, type ThemeCompatibility } from '../api/themes';
import { errorMessageOf, fieldErrorsOf, type FieldError } from '../api/pages';
import { SITE_URL, useSystemInfo } from '../api/system';
import { useAuth } from '../auth/AuthContext';
import { useToast } from '../components/Toast';

/** Darstellung → Themes (ADR-023 Kapitel 9). Nur ADMIN, nur im Modus „themed". */
export default function ThemesPage() {
  const { t } = useTranslation();
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const { data: system } = useSystemInfo(isAdmin);
  const themed = system?.siteMode === 'themed';

  const { data: themes, isPending, isError } = useQuery({
    queryKey: ['themes'],
    queryFn: themesApi.list,
    enabled: isAdmin && themed,
  });
  const [activating, setActivating] = useState<Theme | null>(null);

  if (!isAdmin) return <Notice text={t('themes.adminOnly')} />;
  if (system && !themed) return <Notice text={t('themes.headless')} />;

  return (
    <div className="p-8 max-w-6xl">
      <h1 className="text-xl font-semibold text-gray-900 mb-2">{t('themes.title')}</h1>
      <p className="text-sm text-gray-500 mb-6">{t('themes.hint')}</p>

      <UploadPanel />

      {isError ? (
        <p className="text-sm text-red-600">{t('themes.loadError')}</p>
      ) : isPending || !themes ? (
        <p className="text-sm text-gray-500">{t('common.loading')}</p>
      ) : (
        <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">
          {[...themes]
            .sort((a, b) => Number(b.active) - Number(a.active) || a.name.localeCompare(b.name))
            .map((theme) => (
              <ThemeCard key={theme.id} theme={theme} onActivate={() => setActivating(theme)} />
            ))}
        </div>
      )}

      {activating && <ActivateDialog theme={activating} onClose={() => setActivating(null)} />}
    </div>
  );
}

function Notice({ text }: { text: string }) {
  return (
    <div className="p-8 max-w-3xl">
      <p className="text-sm bg-amber-50 border border-amber-200 text-amber-800 rounded-lg px-4 py-3">{text}</p>
    </div>
  );
}

// ── Upload ──────────────────────────────────────────────────────────────────

function UploadPanel() {
  const { t } = useTranslation();
  const { showToast } = useToast();
  const queryClient = useQueryClient();
  const input = useRef<HTMLInputElement>(null);
  const [dragOver, setDragOver] = useState(false);
  const [progress, setProgress] = useState<number | null>(null);
  const [errors, setErrors] = useState<{ message?: string; fields: FieldError[] } | null>(null);

  const upload = useMutation({
    mutationFn: ({ file, force }: { file: File; force: boolean }) => themesApi.upload(file, force, setProgress),
    onSuccess: (theme) => {
      setProgress(null);
      setErrors(null);
      queryClient.invalidateQueries({ queryKey: ['themes'] });
      queryClient.invalidateQueries({ queryKey: ['menus-config'] });
      showToast(t('themes.installed', { name: theme.name, version: theme.version }));
    },
    onError: (err, { file, force }) => {
      setProgress(null);
      // Gleiche oder ältere Version eines installierten Themes → auf Wunsch trotzdem einspielen
      if (statusOf(err) === 409 && !force && confirm(`${errorMessageOf(err) ?? ''}\n\n${t('themes.forceConfirm')}`)) {
        upload.mutate({ file, force: true });
        return;
      }
      setErrors({ message: errorMessageOf(err) ?? t('themes.uploadError'), fields: fieldErrorsOf(err) });
    },
  });

  const start = (files: FileList | null) => {
    const file = files?.[0];
    if (!file) return;
    if (!file.name.toLowerCase().endsWith('.zip')) {
      setErrors({ message: t('themes.zipOnly'), fields: [] });
      return;
    }
    setErrors(null);
    setProgress(0);
    upload.mutate({ file, force: false });
  };

  const onDrop = (e: DragEvent) => {
    e.preventDefault();
    setDragOver(false);
    start(e.dataTransfer.files);
  };

  return (
    <section className="mb-8">
      <div
        onDragOver={(e) => {
          e.preventDefault();
          setDragOver(true);
        }}
        onDragLeave={() => setDragOver(false)}
        onDrop={onDrop}
        className={`rounded-xl border-2 border-dashed px-5 py-6 flex flex-col sm:flex-row sm:items-center gap-4 transition-colors ${
          dragOver ? 'border-blue-500 bg-blue-50' : 'border-gray-300 bg-white'
        }`}
      >
        <div className="flex-1">
          <p className="text-sm font-medium text-gray-800">{t('themes.uploadTitle')}</p>
          <p className="text-xs text-gray-500 mt-1">{t('themes.uploadHint')}</p>
          <p className="text-xs text-amber-700 mt-2">⚠ {t('themes.securityWarning')}</p>
        </div>
        <div className="shrink-0">
          <input ref={input} type="file" accept=".zip,application/zip" className="hidden" onChange={(e) => {
            start(e.target.files);
            e.target.value = '';
          }} />
          <button
            type="button"
            onClick={() => input.current?.click()}
            disabled={upload.isPending}
            className="bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium px-4 py-2 rounded-lg"
          >
            {upload.isPending ? t('themes.uploading', { progress: progress ?? 0 }) : t('themes.upload')}
          </button>
        </div>
      </div>

      {errors && (
        <div className="mt-3 text-sm bg-red-50 border border-red-200 text-red-800 rounded-lg px-4 py-3">
          <div className="flex justify-between gap-4">
            <p className="font-medium">{errors.message}</p>
            <button type="button" onClick={() => setErrors(null)} className="text-red-500 hover:text-red-700 text-xs">
              {t('common.close')}
            </button>
          </div>
          {errors.fields.length > 0 && (
            <ul className="mt-2 space-y-1 list-disc pl-5 text-xs">
              {errors.fields.map((f, i) => (
                <li key={i}>
                  {f.field !== 'file' && <code className="text-red-600">{f.field}</code>} {f.message}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </section>
  );
}

// ── Kachel ──────────────────────────────────────────────────────────────────

function ThemeCard({ theme, onActivate }: { theme: Theme; onActivate: () => void }) {
  const { t, i18n } = useTranslation();
  const { showToast } = useToast();
  const queryClient = useQueryClient();

  const remove = useMutation({
    mutationFn: () => themesApi.remove(theme.id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['themes'] });
      showToast(t('themes.deleted', { name: theme.name }));
    },
    onError: (err) => showToast(errorMessageOf(err) ?? t('themes.deleteError'), 'error'),
  });

  const locationLabel = (l: Theme['menuLocations'][number]) =>
    l.label?.[i18n.resolvedLanguage ?? 'de'] ?? Object.values(l.label ?? {})[0] ?? l.key;

  return (
    <article
      className={`bg-white rounded-xl border overflow-hidden flex flex-col ${
        theme.active ? 'border-blue-500 ring-2 ring-blue-100' : 'border-gray-200'
      }`}
    >
      <Screenshot theme={theme} />

      <div className="p-4 flex-1 flex flex-col">
        <div className="flex items-start justify-between gap-2">
          <div className="min-w-0">
            <h2 className="font-semibold text-gray-900 truncate">{theme.name}</h2>
            <p className="text-xs text-gray-500">
              {t('themes.version', { version: theme.version })}
              {theme.author?.name && (
                <>
                  {' · '}
                  {theme.author.url ? (
                    <a href={theme.author.url} target="_blank" rel="noopener noreferrer" className="hover:text-gray-700 underline">
                      {theme.author.name}
                    </a>
                  ) : (
                    theme.author.name
                  )}
                </>
              )}
            </p>
          </div>
          <div className="flex flex-wrap justify-end gap-1 shrink-0">
            {theme.active && <Badge className="bg-blue-600 text-white">{t('themes.active')}</Badge>}
            {theme.bundled && <Badge className="bg-gray-100 text-gray-600">{t('themes.bundled')}</Badge>}
            {!theme.intact && <Badge className="bg-red-100 text-red-700">{t('themes.broken')}</Badge>}
          </div>
        </div>

        {theme.description && <p className="text-sm text-gray-600 mt-3 line-clamp-3">{theme.description}</p>}

        <details className="mt-3 text-xs text-gray-600 group">
          <summary className="cursor-pointer text-gray-500 hover:text-gray-800 select-none">{t('themes.details')}</summary>
          <dl className="mt-2 space-y-2">
            <Detail label={t('themes.sectionTypes')}>
              {theme.sectionTypes.map((s) => t(`sections.types.${s}`, { defaultValue: s })).join(', ') || t('common.none')}
            </Detail>
            <Detail label={t('themes.menuLocations')}>
              {theme.menuLocations.map(locationLabel).join(', ') || t('common.none')}
            </Detail>
            {theme.license && <Detail label={t('themes.license')}>{theme.license}</Detail>}
            {theme.homepage && (
              <Detail label={t('themes.homepage')}>
                <a href={theme.homepage} target="_blank" rel="noopener noreferrer" className="text-blue-600 hover:text-blue-800 break-all">
                  {theme.homepage}
                </a>
              </Detail>
            )}
            <Detail label={t('themes.updatedAt')}>{new Date(theme.updatedAt).toLocaleString(i18n.resolvedLanguage)}</Detail>
          </dl>
        </details>

        <div className="mt-auto pt-4 flex items-center gap-2">
          {theme.active ? (
            <a href={SITE_URL} target="_blank" rel="noopener" className="text-sm text-blue-600 hover:text-blue-800">
              {t('themes.viewSite')} ↗
            </a>
          ) : (
            <button
              type="button"
              onClick={onActivate}
              disabled={!theme.intact}
              className="bg-blue-600 hover:bg-blue-700 disabled:opacity-40 text-white text-sm font-medium px-3 py-1.5 rounded-lg"
            >
              {t('themes.activate')}
            </button>
          )}
          {!theme.active && !theme.bundled && (
            <button
              type="button"
              onClick={() => confirm(t('themes.deleteConfirm', { name: theme.name })) && remove.mutate()}
              disabled={remove.isPending}
              className="ml-auto text-sm text-red-600 hover:text-red-800 disabled:opacity-40"
            >
              {t('common.delete')}
            </button>
          )}
        </div>
      </div>
    </article>
  );
}

function Badge({ className, children }: { className: string; children: ReactNode }) {
  return <span className={`text-[11px] font-medium px-2 py-0.5 rounded-full ${className}`}>{children}</span>;
}

function Detail({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div>
      <dt className="font-medium text-gray-700">{label}</dt>
      <dd>{children}</dd>
    </div>
  );
}

/** Vorschaubild über die Admin-API (mit Token), sonst Platzhalter mit Initiale. */
function Screenshot({ theme }: { theme: Theme }) {
  const { data: blob } = useQuery({
    queryKey: ['theme-screenshot', theme.id, theme.updatedAt],
    queryFn: () => themesApi.screenshot(theme.id),
    enabled: theme.screenshot,
    staleTime: Infinity,
  });
  const url = useMemo(() => (blob ? URL.createObjectURL(blob) : null), [blob]);
  useEffect(() => () => {
    if (url) URL.revokeObjectURL(url);
  }, [url]);

  return (
    <div className="aspect-[4/3] bg-gray-100 border-b border-gray-200 overflow-hidden">
      {url ? (
        <img src={url} alt="" className="w-full h-full object-cover object-top" />
      ) : (
        <div className="w-full h-full grid place-items-center text-4xl font-semibold text-gray-300">
          {theme.name.charAt(0).toUpperCase()}
        </div>
      )}
    </div>
  );
}

// ── Aktivieren ──────────────────────────────────────────────────────────────

/** Bestätigung mit Kompatibilitätswarnungen (ADR-023 Kapitel 8) – Warnungen blockieren nicht. */
function ActivateDialog({ theme, onClose }: { theme: Theme; onClose: () => void }) {
  const { t } = useTranslation();
  const { showToast } = useToast();
  const queryClient = useQueryClient();

  const { data: compat, isPending, isError } = useQuery({
    queryKey: ['theme-compatibility', theme.id],
    queryFn: () => themesApi.compatibility(theme.id),
    staleTime: 0,
  });

  const activate = useMutation({
    mutationFn: () => themesApi.activate(theme.id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['themes'] });
      // Menüpositionen kommen aus dem aktiven Theme
      queryClient.invalidateQueries({ queryKey: ['menus-config'] });
      queryClient.invalidateQueries({ queryKey: ['menu'] });
      showToast(t('themes.activated', { name: theme.name }));
      onClose();
    },
    onError: (err) => showToast(errorMessageOf(err) ?? t('themes.activateError'), 'error'),
  });

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" onMouseDown={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        className="bg-white rounded-xl shadow-xl w-full max-w-lg p-6"
        onMouseDown={(e) => e.stopPropagation()}
      >
        <h2 className="text-lg font-semibold text-gray-900 mb-2">{t('themes.activateTitle', { name: theme.name })}</h2>
        <p className="text-sm text-gray-600 mb-4">{t('themes.activateHint')}</p>

        {isPending ? (
          <p className="text-sm text-gray-500">{t('themes.checking')}</p>
        ) : isError ? (
          <p className="text-sm text-amber-700">{t('themes.checkFailed')}</p>
        ) : (
          <CompatibilityReport compat={compat} />
        )}

        <div className="flex justify-end gap-2 mt-6">
          <button type="button" onClick={onClose} className="text-sm px-4 py-2 rounded-lg text-gray-600 hover:bg-gray-100">
            {t('common.cancel')}
          </button>
          <button
            type="button"
            onClick={() => activate.mutate()}
            disabled={isPending || activate.isPending}
            className="bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium px-4 py-2 rounded-lg"
          >
            {compat && !compat.compatible ? t('themes.activateAnyway') : t('themes.activate')}
          </button>
        </div>
      </div>
    </div>
  );
}

function CompatibilityReport({ compat }: { compat: ThemeCompatibility }) {
  const { t } = useTranslation();
  if (compat.compatible) {
    return <p className="text-sm text-green-700 bg-green-50 border border-green-200 rounded-lg px-3 py-2">✓ {t('themes.compatible')}</p>;
  }
  return (
    <div className="text-sm bg-amber-50 border border-amber-200 text-amber-900 rounded-lg px-4 py-3 space-y-2">
      <p className="font-medium">{t('themes.warnings')}</p>
      <ul className="list-disc pl-5 space-y-1">
        {compat.unsupportedSectionTypes.map((s) => (
          <li key={s.type}>
            {t('themes.unsupportedSection', {
              count: s.pages,
              type: t(`sections.types.${s.type}`, { defaultValue: s.type }),
            })}
          </li>
        ))}
        {compat.unusedMenuLocations.map((m) => (
          <li key={m.location}>
            {t('themes.unusedMenu', { count: m.items, location: t(`menus.locations.${m.location}`, { defaultValue: m.location }) })}
          </li>
        ))}
      </ul>
    </div>
  );
}
