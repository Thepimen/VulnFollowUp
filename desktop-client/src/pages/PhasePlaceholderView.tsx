import React from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

interface PhasePlaceholderViewProps {
  title: string;
  subtitle: string;
  phase: string;
  endpointNote?: string;
}

/**
 * Clean, flat placeholder used during Phase 1 for routes implemented in detail
 * in Phases 2–5 so navigation stays complete with zero 404s.
 */
export const PhasePlaceholderView: React.FC<PhasePlaceholderViewProps> = ({
  title,
  subtitle,
  phase,
  endpointNote,
}) => {
  const { activeRole, dataMode, wsState } = useAuth();

  return (
    <section aria-labelledby="placeholder-heading">
      <div className="page-header">
        <div>
          <h1 id="placeholder-heading" className="page-title">
            {title}
          </h1>
          <p className="page-subtitle">{subtitle}</p>
        </div>
        <div className="page-actions">
          <Link to="/dashboard" className="btn btn-sm">
            Volver a Dashboard
          </Link>
        </div>
      </div>

      <div className="empty-state-box">
        <span className="cmd-item-kind">{phase}</span>
        <h2 style={{ fontSize: '0.96rem', fontWeight: 600 }}>
          Módulo enrutado y protegido por RBAC ({activeRole})
        </h2>
        <p
          style={{
            fontSize: '0.82rem',
            color: 'var(--ink-muted)',
            maxWidth: '58ch',
          }}
        >
          La estructura de navegación, el control de acceso por rol y el
          contrato de datos ya están conectados. La interfaz operativa completa
          de este módulo se implementa en la {phase}.
        </p>
        {endpointNote && (
          <code className="vector-pill" style={{ marginTop: '4px' }}>
            {endpointNote}
          </code>
        )}
        <div
          className="mono"
          style={{
            fontSize: '0.72rem',
            color: 'var(--ink-muted)',
            marginTop: '4px',
          }}
        >
          Modo: {dataMode.toUpperCase()} · Canal WS TCP: {wsState.toUpperCase()}
        </div>
      </div>
    </section>
  );
};
