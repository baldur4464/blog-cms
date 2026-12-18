import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../auth/useAuth';
import { useSystemInfo } from '../api/system';

const DISMISSED_KEY = 'blogcms.updateDismissed';

/**
 * Hinweis auf eine neuere Version für ADMIN-Benutzer (ADR-025 Kapitel 8). Ausblenden gilt
 * nur für diese Version; die nächste erscheint wieder.
 */
export default function UpdateNotice() {
  const { user } = useAuth();
  const { t } = useTranslation();
  const isAdmin = user?.role === 'ADMIN';
  const { data: system } = useSystemInfo(isAdmin);
  const [dismissed, setDismissed] = useState(() => localStorage.getItem(DISMISSED_KEY));

  const latest = system?.latestVersion;
  if (!isAdmin || !system || !latest || dismissed === latest) {
    return null;
  }

  const dismiss = () => {
    localStorage.setItem(DISMISSED_KEY, latest);
    setDismissed(latest);
  };

  return (
    <div role="status" className="border-b border-blue-200 bg-blue-50 px-6 py-3 text-sm text-blue-900">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
        <span className="font-medium">
          {t('update.available', { version: latest, current: system.version })}
        </span>
        {system.releaseUrl && (
          <a
            href={system.releaseUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="text-blue-700 underline hover:text-blue-900"
          >
            {t('update.notes')} ↗
          </a>
        )}
        <button
          type="button"
          onClick={dismiss}
          className="ml-auto text-xs text-blue-700 hover:text-blue-900"
        >
          {t('update.dismiss')}
        </button>
      </div>
      <p className="mt-1 text-xs text-blue-800">
        {t('update.howTo')}
      </p>
    </div>
  );
}
