import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AppShell } from './components/AppShell';
import { HttpErrorBanner } from './components/Skeleton';
import { ToastContainer } from './components/ToastContainer';
import { AuthProvider, useAuth } from './context/AuthContext';
import { ToastProvider } from './context/ToastContext';
import { useTheme } from './hooks/useTheme';
import { AssetsPage } from './pages/AssetsPage';
import { DashboardPage } from './pages/DashboardPage';
import { LoginPage } from './pages/LoginPage';
import { PhasePlaceholderView } from './pages/PhasePlaceholderView';
import { ProvidersPage } from './pages/ProvidersPage';
import { VulnerabilitiesPage } from './pages/VulnerabilitiesPage';
import type { UserRole } from './types/api';

const RootRedirect: React.FC = () => {
  const { hasSession } = useAuth();
  return <Navigate to={hasSession ? '/dashboard' : '/login'} replace />;
};

const RequireSession: React.FC<{ children: React.ReactNode }> = ({
  children,
}) => {
  const { hasSession } = useAuth();
  if (!hasSession) {
    return <Navigate to="/login" replace />;
  }
  return <>{children}</>;
};

const RoleGuard: React.FC<{
  allowedRoles: UserRole[];
  children: React.ReactNode;
}> = ({ allowedRoles, children }) => {
  const { activeRole } = useAuth();
  if (!allowedRoles.includes(activeRole)) {
    return (
      <section aria-label="Acceso restringido">
        <div className="page-header">
          <div>
            <h1 className="page-title">Acceso restringido</h1>
            <p className="page-subtitle">
              Tu perfil actual ({activeRole}) no dispone de permisos para esta
              sección.
            </p>
          </div>
        </div>
        <HttpErrorBanner
          status={403}
          message={`Se requiere uno de los siguientes roles: ${allowedRoles.join(', ')}.`}
        />
      </section>
    );
  }
  return <>{children}</>;
};

const AppRoutes: React.FC = () => {
  const { theme, toggleTheme } = useTheme();

  const wrapWithShell = (content: React.ReactNode) => (
    <RequireSession>
      <AppShell theme={theme} onThemeToggle={toggleTheme}>
        {content}
      </AppShell>
    </RequireSession>
  );

  return (
    <Routes>
      <Route path="/" element={<RootRedirect />} />
      <Route
        path="/login"
        element={<LoginPage theme={theme} onThemeToggle={toggleTheme} />}
      />
      <Route path="/dashboard" element={wrapWithShell(<DashboardPage />)} />
      <Route
        path="/ai-assistant"
        element={wrapWithShell(
          <PhasePlaceholderView
            title="AI Assistant"
            subtitle="Asistente defensivo de mitigación y resumen ejecutivo (Green AI: caché local / Amazon Bedrock)."
            phase="FASE 4"
            endpointNote="GET /api/ai/status · POST /api/ai/chat"
          />
        )}
      />
      <Route
        path="/vulnerabilities"
        element={wrapWithShell(<VulnerabilitiesPage />)}
      />
      <Route path="/providers" element={wrapWithShell(<ProvidersPage />)} />
      <Route
        path="/messages"
        element={wrapWithShell(
          <PhasePlaceholderView
            title="Mensajes"
            subtitle="Bandeja en tiempo real sobre WebSocket TCP vinculada a códigos VFU/CVE."
            phase="FASE 4"
            endpointNote="REST /api/messages/threads · WS TCP /ws/messages"
          />
        )}
      />
      <Route path="/assets" element={wrapWithShell(<AssetsPage />)} />
      <Route
        path="/impact-map"
        element={wrapWithShell(
          <PhasePlaceholderView
            title="Mapa de Impacto"
            subtitle="Vista de efecto dominó: Proveedor TIC -> Activos -> Vulnerabilidades abiertas."
            phase="FASE 3"
            endpointNote="GET /api/providers · GET /api/assets · GET /api/vulnerabilities"
          />
        )}
      />
      <Route
        path="/audit"
        element={wrapWithShell(
          <RoleGuard allowedRoles={['ADMIN']}>
            <PhasePlaceholderView
              title="Auditoría"
              subtitle="Registro cronológico de solo lectura (audit_logs) filtrable por actor, hallazgo y fecha."
              phase="FASE 5"
              endpointNote="GET /api/vulnerabilities/{id} (auditTrail)"
            />
          </RoleGuard>
        )}
      />
      <Route
        path="/ops"
        element={wrapWithShell(
          <RoleGuard allowedRoles={['ADMIN', 'ANALYST']}>
            <PhasePlaceholderView
              title="Ops & Procesos"
              subtitle="Importación masiva JSON ACID, exportación ProcessBuilder y validador CVSS FIRST."
              phase="FASE 4"
              endpointNote="POST /api/vulnerabilities/import · GET /api/reports/export · GET /api/health"
            />
          </RoleGuard>
        )}
      />
      <Route
        path="/users"
        element={wrapWithShell(
          <RoleGuard allowedRoles={['ADMIN']}>
            <PhasePlaceholderView
              title="Usuarios y Roles"
              subtitle="Administración de cuentas RBAC (ADMIN, ANALYST, VIEWER) y estado is_active."
              phase="FASE 5"
              endpointNote="Estado local sincronizado con cuentas semilla 02_seed_data.sql"
            />
          </RoleGuard>
        )}
      />
      <Route
        path="/settings"
        element={wrapWithShell(
          <PhasePlaceholderView
            title="Ajustes"
            subtitle="Perfil del operador según rol RBAC, tema visual y estado de la sesión JWT."
            phase="FASE 5"
          />
        )}
      />
      <Route path="*" element={<RootRedirect />} />
    </Routes>
  );
};

export const App: React.FC = () => {
  return (
    <ToastProvider>
      <AuthProvider>
        <BrowserRouter>
          <AppRoutes />
          <ToastContainer />
        </BrowserRouter>
      </AuthProvider>
    </ToastProvider>
  );
};
