import { Outlet, Navigate, useLocation } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../auth/useAuth';
import Sidebar from './Sidebar';
import Footer from './Footer';
import UpdateNotice from './UpdateNotice';

export default function AppLayout() {
  const { user, isLoading } = useAuth();
  const { t } = useTranslation();
  const location = useLocation();

  if (isLoading) {
    return (
      <div className="min-h-screen flex items-center justify-center text-gray-500 text-sm">
        {t('common.loading')}
      </div>
    );
  }

  if (!user) {
    return <Navigate to="/login" replace />;
  }

  // ADR-009 Patch: bei erzwungenem Passwortwechsel ist nur die Passwort-Seite erreichbar
  if (user.passwordChangeRequired && location.pathname !== '/change-password') {
    return <Navigate to="/change-password" replace />;
  }

  return (
    <div className="flex h-screen bg-gray-50">
      <Sidebar />
      <div className="flex-1 min-w-0 flex flex-col h-screen">
        <UpdateNotice />
        <main className="relative flex-1 min-h-0 overflow-auto">
          <Outlet />
        </main>
        <Footer />
      </div>
    </div>
  );
}
