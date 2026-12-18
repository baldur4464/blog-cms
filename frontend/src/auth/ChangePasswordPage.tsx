import { type FormEvent, useId, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import { usersApi } from '../api/users';
import { useAuth } from './useAuth';
import { useToast } from '../components/useToast';

const MIN_LENGTH = 8;

/** Eigenes Passwort ändern – freiwillig oder erzwungen (ADR-009 Patch). */
export default function ChangePasswordPage() {
  const { user, refreshSession } = useAuth();
  const navigate = useNavigate();
  const { showToast } = useToast();
  const { t } = useTranslation();
  const formId = useId();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  const forced = user?.passwordChangeRequired ?? false;

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    if (newPassword.length < MIN_LENGTH) {
      setError(t('changePassword.tooShort', { n: MIN_LENGTH }));
      return;
    }
    if (newPassword !== confirmPassword) {
      setError(t('changePassword.mismatch'));
      return;
    }
    setSaving(true);
    try {
      await usersApi.changePassword({ currentPassword, newPassword });
      // Neues Access Token ohne pwdChange-Claim holen, damit die Sperre im Frontend fällt
      await refreshSession();
      showToast(t('changePassword.saved'));
      navigate('/posts', { replace: true });
    } catch (err) {
      // Lokalisierte Server-Meldung (z. B. falsches aktuelles Passwort) bevorzugen
      const message = axios.isAxiosError(err) ? err.response?.data?.message : undefined;
      setError(message ?? t('changePassword.error'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="p-8 max-w-md">
      <h1 className="text-xl font-semibold text-gray-900 mb-2">{t('changePassword.title')}</h1>
      {forced && (
        <p className="text-sm text-amber-800 bg-amber-50 border border-amber-200 rounded-lg px-3 py-2 mb-4">
          {t('changePassword.forced')}
        </p>
      )}

      <form onSubmit={handleSubmit} className="bg-white rounded-xl border border-gray-200 p-5 shadow-sm space-y-4">
        {error && <p className="text-red-500 text-sm" role="alert">{error}</p>}
        <div>
          <label htmlFor={`${formId}-current`} className="block text-sm font-medium text-gray-700 mb-1">{t('changePassword.current')}</label>
          <input
            id={`${formId}-current`}
            type="password"
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            required
            autoFocus
            autoComplete="current-password"
            className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
        </div>
        <div>
          <label htmlFor={`${formId}-new`} className="block text-sm font-medium text-gray-700 mb-1">{t('changePassword.new')}</label>
          <input
            id={`${formId}-new`}
            type="password"
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            required
            minLength={MIN_LENGTH}
            autoComplete="new-password"
            className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
        </div>
        <div>
          <label htmlFor={`${formId}-confirm`} className="block text-sm font-medium text-gray-700 mb-1">{t('changePassword.confirm')}</label>
          <input
            id={`${formId}-confirm`}
            type="password"
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            required
            autoComplete="new-password"
            className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
        </div>
        <button
          type="submit"
          disabled={saving}
          className="bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium px-5 py-2 rounded-lg transition-colors"
        >
          {saving ? t('common.saving') : t('changePassword.submit')}
        </button>
      </form>
    </div>
  );
}
