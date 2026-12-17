import {
  cloneElement,
  type FormEvent,
  type InputHTMLAttributes,
  type ReactElement,
  type ReactNode,
  useId,
  useState,
} from 'react';

type InputProps = InputHTMLAttributes<HTMLInputElement>;
import { Link, Navigate, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useQueryClient } from '@tanstack/react-query';
import axios from 'axios';
import { setupApi, useSetupStatus } from '../api/setup';
import { useSystemInfo } from '../api/system';
import { useAuth } from '../auth/useAuth';
import Footer from '../layout/Footer';

const MIN_PASSWORD = 8;
const USERNAME_PATTERN = /^[a-zA-Z0-9_.-]{3,50}$/;

type Step = 'token' | 'account' | 'site' | 'done';
const STEPS: Step[] = ['token', 'account', 'site', 'done'];

const inputClass =
  'w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500';
const primaryButton =
  'bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-medium px-4 py-2 rounded-lg text-sm transition-colors';
const secondaryButton = 'text-sm text-gray-600 hover:text-gray-900 px-3 py-2';

/** Einrichtungsassistent (ADR-026 Kapitel 6): Token, Admin-Konto, Website, fertig. */
export default function SetupPage() {
  const { t, i18n } = useTranslation();
  const { user, isLoading: authLoading, startSession } = useAuth();
  const queryClient = useQueryClient();
  const [params] = useSearchParams();
  const status = useSetupStatus();

  const [step, setStep] = useState<Step>('token');
  const [token, setToken] = useState(params.get('token') ?? '');
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [siteTitle, setSiteTitle] = useState('');
  const [tagline, setTagline] = useState('');
  const [error, setError] = useState('');
  const [closed, setClosed] = useState(false);
  const [saving, setSaving] = useState(false);

  const systemInfo = useSystemInfo(step === 'done');

  if (status.isLoading || authLoading) {
    return <Frame>{<p className="text-sm text-gray-500">{t('common.loading')}</p>}</Frame>;
  }
  // Bereits eingerichtet (und nicht gerade eben): normale Anmeldung
  if (step !== 'done' && !status.data?.required) {
    return <Navigate to={user ? '/posts' : '/login'} replace />;
  }

  const go = (next: Step) => {
    setError('');
    setStep(next);
  };

  const submitToken = (e: FormEvent) => {
    e.preventDefault();
    if (!token.trim()) {
      setError(t('setup.tokenRequired'));
      return;
    }
    go('account');
  };

  const submitAccount = (e: FormEvent) => {
    e.preventDefault();
    if (!USERNAME_PATTERN.test(username)) {
      setError(t('setup.usernameInvalid'));
      return;
    }
    if (password.length < MIN_PASSWORD) {
      setError(t('changePassword.tooShort', { n: MIN_PASSWORD }));
      return;
    }
    if (password !== confirm) {
      setError(t('changePassword.mismatch'));
      return;
    }
    go('site');
  };

  const submitSite = async (e: FormEvent) => {
    e.preventDefault();
    if (!siteTitle.trim()) {
      setError(t('setup.siteTitleRequired'));
      return;
    }
    setError('');
    setSaving(true);
    try {
      const res = await setupApi.complete({
        token: token.trim(),
        username,
        email,
        password,
        siteTitle: siteTitle.trim(),
        tagline: tagline.trim(),
        adminLocale: i18n.resolvedLanguage ?? i18n.language,
      });
      startSession(res.accessToken);
      queryClient.setQueryData(['setup-status'], { required: false, publicUrl: null });
      setPassword('');
      setConfirm('');
      go('done');
    } catch (err) {
      const httpStatus = axios.isAxiosError(err) ? err.response?.status : undefined;
      const data = axios.isAxiosError(err) ? err.response?.data : undefined;
      const message: string = data?.errors?.[0]?.message ?? data?.message ?? t('setup.error');
      if (httpStatus === 403 || httpStatus === 429) {
        // Token falsch oder gesperrt: zurück zum ersten Schritt
        setStep('token');
      } else if (httpStatus === 404 || httpStatus === 409) {
        setClosed(true);
      }
      setError(message);
    } finally {
      setSaving(false);
    }
  };

  const errorBox = error && <p className="text-red-600 text-sm" role="alert">{error}</p>;
  const index = STEPS.indexOf(step);

  return (
    <Frame>
      <ol className="flex gap-2 mb-6" aria-label={t('setup.progress')}>
        {STEPS.map((s, i) => (
          <li
            key={s}
            aria-current={s === step ? 'step' : undefined}
            className={`flex-1 h-1.5 rounded-full ${i <= index ? 'bg-blue-600' : 'bg-gray-200'}`}
          >
            <span className="sr-only">{t(`setup.step.${s}`)}</span>
          </li>
        ))}
      </ol>

      {closed ? (
        <div className="space-y-4">
          {errorBox}
          <Link to="/login" className={primaryButton}>{t('login.submit')}</Link>
        </div>
      ) : step === 'token' ? (
        <form onSubmit={submitToken} className="space-y-4" noValidate>
          <Heading title={t('setup.welcomeTitle')} text={t('setup.welcomeText')} />
          <Field label={t('setup.token')} hint={t('setup.tokenHint')}>
            <input
              value={token}
              onChange={(e) => setToken(e.target.value)}
              autoFocus
              autoComplete="off"
              spellCheck={false}
              className={`${inputClass} font-mono`}
            />
          </Field>
          {errorBox}
          <div className="flex justify-end">
            <button type="submit" className={primaryButton}>{t('common.next')}</button>
          </div>
        </form>
      ) : step === 'account' ? (
        <form onSubmit={submitAccount} className="space-y-4" noValidate>
          <Heading title={t('setup.accountTitle')} text={t('setup.accountText')} />
          <Field label={t('login.username')}>
            <input value={username} onChange={(e) => setUsername(e.target.value)} autoFocus
              autoComplete="username" className={inputClass} />
          </Field>
          <Field label={t('setup.email')}>
            <input type="email" value={email} onChange={(e) => setEmail(e.target.value)}
              autoComplete="email" required className={inputClass} />
          </Field>
          <Field label={t('login.password')} hint={t('changePassword.tooShort', { n: MIN_PASSWORD })}>
            <input type="password" value={password} onChange={(e) => setPassword(e.target.value)}
              autoComplete="new-password" className={inputClass} />
          </Field>
          <Field label={t('setup.passwordConfirm')}>
            <input type="password" value={confirm} onChange={(e) => setConfirm(e.target.value)}
              autoComplete="new-password" className={inputClass} />
          </Field>
          <p className="text-xs text-gray-500">{t('setup.languageHint')}</p>
          {errorBox}
          <div className="flex justify-between">
            <button type="button" onClick={() => go('token')} className={secondaryButton}>{t('common.prev')}</button>
            <button type="submit" className={primaryButton}>{t('common.next')}</button>
          </div>
        </form>
      ) : step === 'site' ? (
        <form onSubmit={submitSite} className="space-y-4" noValidate>
          <Heading title={t('setup.siteTitle')} text={t('setup.siteText')} />
          <Field label={t('setup.siteName')}>
            <input value={siteTitle} onChange={(e) => setSiteTitle(e.target.value)} autoFocus
              maxLength={100} className={inputClass} />
          </Field>
          <Field label={t('setup.tagline')}>
            <input value={tagline} onChange={(e) => setTagline(e.target.value)} maxLength={255}
              className={inputClass} />
          </Field>
          {status.data?.publicUrl ? (
            <p className="text-sm text-gray-600">
              {t('setup.publicUrl')}{' '}
              <span className="font-mono text-gray-900">{status.data.publicUrl}</span>
            </p>
          ) : (
            <p className="text-sm text-amber-800 bg-amber-50 border border-amber-200 rounded-lg px-3 py-2">
              {t('setup.publicUrlMissing')}
            </p>
          )}
          {errorBox}
          <div className="flex justify-between">
            <button type="button" onClick={() => go('account')} className={secondaryButton}>{t('common.prev')}</button>
            <button type="submit" disabled={saving} className={primaryButton}>
              {saving ? t('setup.finishing') : t('setup.finish')}
            </button>
          </div>
        </form>
      ) : (
        <div className="space-y-4">
          <Heading title={t('setup.doneTitle')} text={t('setup.doneText')} />
          <ul className="space-y-2 text-sm">
            <li><Link to="/pages/new" className="text-blue-600 hover:underline">{t('setup.nextPage')}</Link></li>
            {systemInfo.data?.siteMode !== 'headless' && (
              <li><Link to="/themes" className="text-blue-600 hover:underline">{t('setup.nextThemes')}</Link></li>
            )}
            <li><Link to="/settings" className="text-blue-600 hover:underline">{t('setup.nextSettings')}</Link></li>
          </ul>
          <div className="flex justify-end">
            <Link to="/posts" className={primaryButton}>{t('setup.toAdmin')}</Link>
          </div>
        </div>
      )}
    </Frame>
  );
}

function Frame({ children }: { children: ReactNode }) {
  return (
    <div className="min-h-screen bg-gray-50 flex flex-col">
      <div className="flex-1 flex items-center justify-center p-4">
        <div className="bg-white rounded-xl shadow-md p-8 w-full max-w-md">
          <h1 className="text-sm font-semibold text-gray-500 mb-4">Blog CMS</h1>
          {children}
        </div>
      </div>
      <Footer />
    </div>
  );
}

function Heading({ title, text }: { title: string; text: string }) {
  return (
    <div>
      <h2 className="text-xl font-semibold text-gray-900 mb-1">{title}</h2>
      <p className="text-sm text-gray-600">{text}</p>
    </div>
  );
}

function Field({ label, hint, children }: { label: string; hint?: string; children: ReactElement<InputProps> }) {
  const id = useId();
  const hintId = `${id}-hint`;
  return (
    <div>
      <label htmlFor={id} className="block text-sm font-medium text-gray-700 mb-1">{label}</label>
      {cloneElement(children, { id, 'aria-describedby': hint ? hintId : undefined })}
      {hint && <p id={hintId} className="text-xs text-gray-500 mt-1">{hint}</p>}
    </div>
  );
}
