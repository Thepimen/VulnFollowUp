import React, { useEffect, useMemo, useState } from 'react';
import { NavLink, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { es } from '../i18n/es';
import type { ThemeMode } from '../hooks/useTheme';
import type { GlobalEnvironmentFilter, UserRole } from '../types/api';
import { BrandLogo } from './BrandLogo';
import { CommandPaletteModal } from './CommandPaletteModal';
import { SkipLink } from './SkipLink';
import {
  AssetIcon,
  AuditIcon,
  CloseIcon,
  DashboardIcon,
  ImpactMapIcon,
  LogoutIcon,
  MenuIcon,
  MessageIcon,
  MoonIcon,
  OpsTerminalIcon,
  ProviderIcon,
  SearchIcon,
  SettingsIcon,
  SparkleAiIcon,
  SunIcon,
  UsersIcon,
  VulnerabilityIcon,
} from './icons/SvgIcons';

interface AppShellProps {
  lang?: 'es' | 'en';
  onLangToggle?: () => void;
  theme: ThemeMode;
  onThemeToggle: () => void;
  children: React.ReactNode;
}

interface NavItem {
  to: string;
  label: string;
  icon: React.ReactNode;
  roles: UserRole[];
  section?: string;
}

interface NavGroup {
  id: string;
  label?: string;
  items: NavItem[];
}

const ENV_OPTIONS: GlobalEnvironmentFilter[] = [
  'ALL',
  'PRODUCTION',
  'STAGING',
  'DEVELOPMENT',
];

export const AppShell: React.FC<AppShellProps> = ({
  theme,
  onThemeToggle,
  children,
}) => {
  const {
    user,
    activeRole,
    dataMode,
    backendStatus,
    wsState,
    environmentFilter,
    setEnvironmentFilter,
    switchDemoRole,
    logout,
    refreshBackendHealth,
  } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();
  const location = useLocation();
  const [cmdOpen, setCmdOpen] = useState(false);
  const [sidebarOpen, setSidebarOpen] = useState(false);

  useEffect(() => {
    const handleGlobalKey = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setCmdOpen((prev) => !prev);
      }
      if (e.key === 'Escape' && sidebarOpen) {
        setSidebarOpen(false);
      }
    };
    window.addEventListener('keydown', handleGlobalKey);
    return () => window.removeEventListener('keydown', handleGlobalKey);
  }, [sidebarOpen]);

  useEffect(() => {
    setSidebarOpen(false);
  }, [location.pathname]);

  const navGroups = useMemo<NavGroup[]>(() => {
    const allGroups: NavGroup[] = [
      {
        id: 'primary',
        items: [
          {
            to: '/dashboard',
            label: es.nav.dashboard,
            icon: <DashboardIcon size={15} />,
            roles: ['ADMIN', 'ANALYST', 'VIEWER'],
          },
          {
            to: '/ai-assistant',
            label: es.nav.aiAssistant,
            icon: <SparkleAiIcon size={15} />,
            roles: ['ADMIN', 'ANALYST', 'VIEWER'],
          },
        ],
      },
      {
        id: 'triage',
        label: es.navGroups.triage,
        items: [
          {
            to: '/vulnerabilities',
            label: es.nav.vulnerabilities,
            icon: <VulnerabilityIcon size={15} />,
            roles: ['ADMIN', 'ANALYST', 'VIEWER'],
            section: es.navGroups.triage,
          },
          {
            to: '/providers',
            label: es.nav.providers,
            icon: <ProviderIcon size={15} />,
            roles: ['ADMIN', 'ANALYST', 'VIEWER'],
            section: es.navGroups.triage,
          },
          {
            to: '/messages',
            label: es.nav.messages,
            icon: <MessageIcon size={15} />,
            roles: ['ADMIN', 'ANALYST', 'VIEWER'],
            section: es.navGroups.triage,
          },
        ],
      },
      {
        id: 'explore',
        label: es.navGroups.explore,
        items: [
          {
            to: '/assets',
            label: es.nav.assets,
            icon: <AssetIcon size={15} />,
            roles: ['ADMIN', 'ANALYST', 'VIEWER'],
            section: es.navGroups.explore,
          },
          {
            to: '/impact-map',
            label: es.nav.impactMap,
            icon: <ImpactMapIcon size={15} />,
            roles: ['ADMIN', 'ANALYST', 'VIEWER'],
            section: es.navGroups.explore,
          },
          {
            to: '/audit',
            label: es.nav.audit,
            icon: <AuditIcon size={15} />,
            roles: ['ADMIN'],
            section: es.navGroups.explore,
          },
        ],
      },
      {
        id: 'operations',
        label: es.navGroups.operations,
        items: [
          {
            to: '/ops',
            label: es.nav.ops,
            icon: <OpsTerminalIcon size={15} />,
            roles: ['ADMIN', 'ANALYST'],
            section: es.navGroups.operations,
          },
        ],
      },
      {
        id: 'config',
        label: es.navGroups.config,
        items: [
          {
            to: '/users',
            label: es.nav.users,
            icon: <UsersIcon size={15} />,
            roles: ['ADMIN'],
            section: es.navGroups.config,
          },
          {
            to: '/settings',
            label: es.nav.settings,
            icon: <SettingsIcon size={15} />,
            roles: ['ADMIN', 'ANALYST', 'VIEWER'],
            section: es.navGroups.config,
          },
        ],
      },
    ];

    return allGroups
      .map((group) => ({
        ...group,
        items: group.items.filter((item) => item.roles.includes(activeRole)),
      }))
      .filter((group) => group.items.length > 0);
  }, [activeRole]);

  const breadcrumb = useMemo(() => {
    const flat = navGroups.flatMap((g) => g.items);
    const current = flat.find((item) =>
      location.pathname.startsWith(item.to)
    );
    return {
      section: current?.section ?? null,
      page: current?.label ?? es.nav.dashboard,
    };
  }, [navGroups, location.pathname]);

  const handleLogout = () => {
    logout();
    notify('Sesión cerrada', 'Has salido de la consola VulnFollowUp.', 'info');
    navigate('/login');
  };

  const handleHealthRecheck = async () => {
    const status = await refreshBackendHealth();
    notify(
      status === 'online' ? 'Backend conectado' : 'Backend no disponible',
      status === 'online'
        ? 'GET /api/health respondió UP en Spring Boot.'
        : 'Sin conexión en localhost:8080. Operando en Modo Demo Offline.',
      status === 'online' ? 'success' : 'warning'
    );
  };

  const apiLabel =
    backendStatus === 'online'
      ? dataMode === 'live' && wsState === 'connected'
        ? 'API / WS UP'
        : es.topbar.apiOnline
      : backendStatus === 'checking'
        ? es.topbar.apiChecking
        : es.topbar.apiDemo;

  return (
    <>
      <SkipLink />
      <div className="app-layout">
        <div
          className={`sidebar-backdrop ${sidebarOpen ? 'sidebar-open' : ''}`}
          aria-hidden="true"
          onClick={() => setSidebarOpen(false)}
        />

        <aside
          className={`app-sidebar ${sidebarOpen ? 'sidebar-open' : ''}`}
          aria-label="Navegación principal"
        >
          <div className="sidebar-top">
            <div className="brand-block">
              <NavLink to="/dashboard" className="brand-title">
                <BrandLogo size={24} showWordmark />
              </NavLink>
              <button
                type="button"
                className="sidebar-close-btn"
                onClick={() => setSidebarOpen(false)}
                aria-label={es.topbar.closeMenu}
              >
                <CloseIcon size={14} />
              </button>
            </div>

            <button
              type="button"
              className="sidebar-search-trigger"
              onClick={() => setCmdOpen(true)}
              aria-label="Abrir búsqueda rápida global (Control más K)"
            >
              <span className="sidebar-search-left">
                <SearchIcon size={13} />
                <span>{es.topbar.searchPlaceholder}</span>
              </span>
              <kbd className="kbd-chip">Ctrl K</kbd>
            </button>

            <nav aria-label="Secciones de la consola" className="nav-sections">
              {navGroups.map((group) => (
                <div key={group.id} className="nav-group">
                  {group.label && (
                    <div className="nav-group-label">{group.label}</div>
                  )}
                  <ul className="nav-list">
                    {group.items.map((item) => (
                      <li key={item.to}>
                        <NavLink to={item.to} className="nav-link">
                          {item.icon}
                          <span>{item.label}</span>
                        </NavLink>
                      </li>
                    ))}
                  </ul>
                </div>
              ))}
            </nav>
          </div>

          <div className="sidebar-footer">
            <button
              type="button"
              className={`connectivity-pill connectivity-${backendStatus}`}
              onClick={handleHealthRecheck}
              title="Comprobar estado de /api/health y canal WebSocket TCP"
            >
              <span className="connectivity-dot" aria-hidden="true" />
              <span className="mono" style={{ fontSize: '0.72rem' }}>
                {backendStatus === 'online'
                  ? `API UP · WS ${wsState === 'connected' ? 'OK' : 'IDLE'}`
                  : backendStatus === 'checking'
                    ? 'Comprobando API...'
                    : 'Modo Demo Offline'}
              </span>
            </button>
            <div className="sidebar-footer-meta">
              <span>{es.brand.shortMeta}</span>
            </div>
          </div>
        </aside>

        <div className="app-main-wrapper">
          <header className="app-topbar">
            <div className="topbar-left">
              <button
                type="button"
                className="mobile-menu-btn"
                onClick={() => setSidebarOpen(true)}
                aria-label={es.topbar.openMenu}
              >
                <MenuIcon size={16} />
              </button>

              <nav className="breadcrumb" aria-label="Ruta de navegación">
                <span className="breadcrumb-root">{es.brand.name}</span>
                {breadcrumb.section && (
                  <>
                    <span className="breadcrumb-sep" aria-hidden="true">
                      /
                    </span>
                    <span>{breadcrumb.section}</span>
                  </>
                )}
                <span className="breadcrumb-sep" aria-hidden="true">
                  /
                </span>
                <span className="breadcrumb-current">{breadcrumb.page}</span>
              </nav>

              <div
                className="env-switcher"
                role="group"
                aria-label={es.topbar.envLabel}
              >
                {ENV_OPTIONS.map((env) => (
                  <button
                    key={env}
                    type="button"
                    className={`env-btn ${
                      environmentFilter === env ? 'env-btn-active' : ''
                    }`}
                    aria-pressed={environmentFilter === env}
                    onClick={() => setEnvironmentFilter(env)}
                  >
                    {es.environments[env]}
                  </button>
                ))}
              </div>
            </div>

            <div className="topbar-controls">
              <button
                type="button"
                className="status-indicator-btn"
                onClick={handleHealthRecheck}
                title="Comprobar estado de la API"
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
                <span className="status-indicator-label">{apiLabel}</span>
              </button>

              <button
                type="button"
                className="icon-btn"
                onClick={onThemeToggle}
                aria-pressed={theme === 'light'}
                aria-label={
                  theme === 'dark'
                    ? es.topbar.themeToLight
                    : es.topbar.themeToDark
                }
                title={
                  theme === 'dark'
                    ? es.topbar.themeToLight
                    : es.topbar.themeToDark
                }
              >
                {theme === 'dark' ? (
                  <SunIcon size={14} />
                ) : (
                  <MoonIcon size={14} />
                )}
              </button>

              <div className="operator-chip">
                <span
                  className={`operator-dot ${
                    dataMode === 'live'
                      ? 'operator-dot-live'
                      : 'operator-dot-demo'
                  }`}
                  aria-hidden="true"
                />
                <span className="operator-name mono">{user.username}</span>
                {dataMode === 'demo' ? (
                  <select
                    id="rbac-role-select"
                    className="operator-role-select"
                    value={activeRole}
                    onChange={(e) =>
                      switchDemoRole(e.target.value as UserRole)
                    }
                    aria-label="Cambiar rol RBAC en modo demo"
                  >
                    <option value="ADMIN">ADMIN</option>
                    <option value="ANALYST">ANALYST</option>
                    <option value="VIEWER">VIEWER</option>
                  </select>
                ) : (
                  <span className="operator-role-tag">{activeRole}</span>
                )}
                <button
                  type="button"
                  className="operator-logout-btn"
                  onClick={handleLogout}
                  aria-label="Cerrar sesión"
                  title="Cerrar sesión"
                >
                  <LogoutIcon size={13} />
                </button>
              </div>
            </div>
          </header>

          <main id="main-content" className="app-main" tabIndex={-1}>
            {children}
          </main>
        </div>
      </div>

      <CommandPaletteModal
        isOpen={cmdOpen}
        onClose={() => setCmdOpen(false)}
        onToggleTheme={onThemeToggle}
      />
    </>
  );
};
