import { NavLink } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../auth/useAuth';
import { SITE_URL, useSystemInfo } from '../api/system';

// editorOnly: Seiten & Menüs nur für EDITOR/ADMIN (ADR-020 Kapitel 9)
const navItems = [
  { to: '/posts', labelKey: 'nav.posts' },
  { to: '/pages', labelKey: 'nav.pages', editorOnly: true },
  { to: '/menus', labelKey: 'nav.menus', editorOnly: true },
  { to: '/categories', labelKey: 'nav.categories' },
  { to: '/tags', labelKey: 'nav.tags' },
  { to: '/media', labelKey: 'nav.media' },
  // ADR-022: lesen EDITOR/ADMIN, ändern nur ADMIN
  { to: '/settings', labelKey: 'nav.settings', editorOnly: true },
];

const linkClass = ({ isActive }: { isActive: boolean }) =>
  `block px-3 py-2 rounded-lg text-sm transition-colors ${
    isActive ? 'bg-blue-600 text-white' : 'hover:bg-gray-700 hover:text-white'
  }`;

export default function Sidebar() {
  const { user, logout } = useAuth();
  const { t } = useTranslation();
  const isAdmin = user?.role === 'ADMIN';
  // ADR-023: „Darstellung" nur im Modus themed und nur für ADMIN
  const { data: system } = useSystemInfo(isAdmin);
  const showAppearance = isAdmin && system?.siteMode === 'themed';

  return (
    <aside className="w-56 bg-gray-900 text-gray-300 flex flex-col h-screen overflow-y-auto shrink-0">
      <div className="px-4 py-5 border-b border-gray-700">
        <span className="text-white font-semibold text-sm tracking-wide">Blog CMS</span>
      </div>

      <nav className="flex-1 py-4 space-y-1 px-2">
        {navItems
          .filter((item) => !item.editorOnly || user?.role === 'ADMIN' || user?.role === 'EDITOR')
          .map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            className={({ isActive }) =>
              `block px-3 py-2 rounded-lg text-sm transition-colors ${
                isActive
                  ? 'bg-blue-600 text-white'
                  : 'hover:bg-gray-700 hover:text-white'
              }`
            }
          >
            {t(item.labelKey)}
          </NavLink>
        ))}
        {user?.role === 'ADMIN' && (
          <NavLink
            to="/users"
            className={({ isActive }) =>
              `block px-3 py-2 rounded-lg text-sm transition-colors ${
                isActive
                  ? 'bg-blue-600 text-white'
                  : 'hover:bg-gray-700 hover:text-white'
              }`
            }
          >
            {t('nav.users')}
          </NavLink>
        )}
        {showAppearance && (
          <>
            <p className="px-3 pt-4 pb-1 text-[11px] font-semibold uppercase tracking-wider text-gray-500">
              {t('nav.appearance')}
            </p>
            <NavLink to="/themes" className={linkClass}>
              {t('nav.themes')}
            </NavLink>
          </>
        )}
      </nav>

      {system?.siteMode === 'themed' && (
        <a
          href={SITE_URL}
          target="_blank"
          rel="noopener"
          className="mx-2 mb-2 px-3 py-2 rounded-lg text-sm text-gray-400 hover:bg-gray-700 hover:text-white transition-colors"
        >
          {t('nav.viewSite')} ↗
        </a>
      )}

      <div className="px-4 py-4 border-t border-gray-700">
        <p className="text-xs text-gray-500 truncate mb-2">{user?.username}</p>
        <NavLink
          to="/change-password"
          className="block text-xs text-gray-400 hover:text-white transition-colors mb-1"
        >
          {t('nav.changePassword')}
        </NavLink>
        <button
          onClick={logout}
          className="text-xs text-gray-400 hover:text-white transition-colors"
        >
          {t('common.logout')}
        </button>
      </div>
    </aside>
  );
}
