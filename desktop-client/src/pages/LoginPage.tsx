import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { BrandLogo } from '../components/BrandLogo';
import { MoonIcon, RefreshIcon, SunIcon } from '../components/icons/SvgIcons';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { es } from '../i18n/es';
import type { ThemeMode } from '../hooks/useTheme';
import { API_BASE_URL, ApiClientError } from '../services/apiClient';
import type { UserRole } from '../types/api';

interface LoginPageProps {
  theme: ThemeMode;
  onThemeToggle: () => void;
}

const SEED_ACCOUNTS: Array<{
  username: string;
  role: UserRole;
  summary: string;
}> = [
  {
    username: 'admin_dora',
    role: 'ADMIN',
    summary: 'Gobernanza DORA, cierre CERRADA, auditoría y usuarios.',
  },
  {
    username: 'analyst_soc',
    role: 'ANALYST',
    summary: 'Triaje CVSS, activos, importación ACID y exportación.',
  },
  {
    username: 'auditor_viewer',
    role: 'VIEWER',
    summary: 'Solo lectura ejecutiva y simulador What-If.',
  },
];

export const LoginPage: React.FC<LoginPageProps> = ({
  theme,
  onThemeToggle,
}) => {
  const { backendStatus, loginLive, enterDemoMode, refreshBackendHealth } =
    useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();

  const [username, setUsername] = useState('admin_dora');
  const [password, setPassword] = useState('AdminDora#2026!');
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setSubmitting(true);

    try {
      const loggedUser = await loginLive(username.trim(), password);
      notify(
        'Sesión iniciada',
        `Autenticado como ${loggedUser.username} (${loggedUser.role}).`,
        'success'
      );
      navigate('/dashboard');
    } catch (err) {
      if (err instanceof ApiClientError && err.isNetworkError) {
        setErrorMessage(
          `Sin conexión con el backend en ${API_BASE_URL}. Inicia Spring Boot o utiliza un acceso Demo.`
        );
      } else {
        setErrorMessage(
          err instanceof Error
            ? err.message
            : 'Credenciales inválidas (HTTP 401).'
        );
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleEnterDemo = (role: UserRole) => {
    enterDemoMode(role);
    notify(
      `Modo Demo (${role})`,
      'Consola operativa en memoria local con datos de referencia.',
      'info'
    );
    navigate('/dashboard');
  };

  return (
    <main className="login-page" id="main-content">
      <div className="login-topbar-util">
        <button
          type="button"
          className="status-indicator-btn"
          onClick={() => void refreshBackendHealth()}
          title="Comprobar /api/health"
        >
          <span
            className="connectivity-dot"
            style={{
              backgroundColor:
                backendStatus === 'online'
                  ? 'var(--sev-low-border)'
                  : backendStatus === 'checking'
                    ? 'var(--nav-accent)'
                    : 'var(--sev-medium-border)',
            }}
            aria-hidden="true"
          />
          <span>
            {backendStatus === 'online'
              ? 'API UP'
              : backendStatus === 'checking'
                ? 'API...'
                : 'API OFFLINE'}
          </span>
          <RefreshIcon size={11} />
        </button>

        <button
          type="button"
          className="icon-btn"
          onClick={onThemeToggle}
          aria-pressed={theme === 'light'}
          aria-label={
            theme === 'dark' ? es.topbar.themeToLight : es.topbar.themeToDark
          }
        >
          {theme === 'dark' ? <SunIcon size={14} /> : <MoonIcon size={14} />}
        </button>
      </div>

      <section className="login-glass-card" aria-labelledby="login-heading">
        <div className="login-brand-header">
          <BrandLogo size={36} showWordmark />
          <h1
            id="login-heading"
            style={{
              fontSize: '1.08rem',
              fontWeight: 600,
              marginTop: '10px',
              color: 'var(--ink-primary)',
            }}
          >
            {es.login.title}
          </h1>
          <p className="login-subtitle">{es.login.subtitle}</p>
        </div>

        {errorMessage && (
          <div className="inline-alert inline-alert-error" role="alert">
            {errorMessage}
          </div>
        )}

        <form
          onSubmit={handleSubmit}
          style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}
        >
          <div className="form-field">
            <label htmlFor="login-username" className="form-label">
              {es.login.usernameLabel}
            </label>
            <input
              id="login-username"
              type="text"
              className="form-input mono"
              required
              autoComplete="username"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
            />
          </div>

          <div className="form-field">
            <label htmlFor="login-password" className="form-label">
              {es.login.passwordLabel}
            </label>
            <input
              id="login-password"
              type="password"
              className="form-input"
              required
              autoComplete="current-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <button
            type="submit"
            className="btn btn-primary"
            disabled={submitting}
            style={{ width: '100%', height: '38px', marginTop: '2px' }}
          >
            {submitting ? es.login.submitting : es.login.submit}
          </button>
        </form>

        <div className="login-divider">{es.login.divider}</div>

        <div className="login-seed-list">
          {SEED_ACCOUNTS.map((acc) => (
            <div key={acc.username} className="seed-account-row">
              <div style={{ minWidth: 0 }}>
                <div
                  style={{
                    fontSize: '0.78rem',
                    fontWeight: 600,
                    color: 'var(--ink-primary)',
                  }}
                >
                  <span className="mono">{acc.username}</span>{' '}
                  <span
                    className="mono"
                    style={{ color: 'var(--nav-accent)', fontSize: '0.7rem' }}
                  >
                    {acc.role}
                  </span>
                </div>
                <div
                  style={{
                    fontSize: '0.72rem',
                    color: 'var(--ink-muted)',
                    overflow: 'hidden',
                    textOverflow: 'ellipsis',
                    whiteSpace: 'nowrap',
                  }}
                >
                  {acc.summary}
                </div>
              </div>
              <div style={{ display: 'flex', gap: '5px', flexShrink: 0 }}>
                <button
                  type="button"
                  className="btn btn-sm"
                  onClick={() => {
                    setUsername(acc.username);
                    setErrorMessage(null);
                  }}
                >
                  {es.login.fillBtn}
                </button>
                <button
                  type="button"
                  className="btn btn-sm btn-sapphire"
                  onClick={() => handleEnterDemo(acc.role)}
                >
                  {es.login.demoPrefix}
                </button>
              </div>
            </div>
          ))}
        </div>
      </section>

      <div className="login-footer-note">
        JWT HS256 · WebSocket TCP (/ws/messages) · {API_BASE_URL}
      </div>
    </main>
  );
};
