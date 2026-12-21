import React from 'react';
import { es } from '../i18n/es';
import { AlertIcon, RefreshIcon } from './icons/SvgIcons';

export const TableSkeleton: React.FC<{ rows?: number }> = ({ rows = 6 }) => (
  <div className="panel" aria-busy="true" aria-live="polite" aria-label="Cargando datos">
    <div className="skeleton-stack">
      {Array.from({ length: rows }).map((_, idx) => (
        <div
          key={idx}
          className="skeleton-line"
          style={{ width: idx % 2 === 0 ? '100%' : '86%', height: '24px' }}
        />
      ))}
    </div>
  </div>
);

export const PanelSkeleton: React.FC<{ lines?: number }> = ({ lines = 3 }) => (
  <div className="skeleton-stack" aria-busy="true" aria-live="polite" aria-label="Cargando panel">
    {Array.from({ length: lines }).map((_, idx) => (
      <div
        key={idx}
        className="skeleton-line"
        style={{ width: `${96 - idx * 14}%` }}
      />
    ))}
  </div>
);

interface HttpErrorBannerProps {
  status?: number;
  message: string;
  onRetry?: () => void;
  retryLabel?: string;
}

export const HttpErrorBanner: React.FC<HttpErrorBannerProps> = ({
  status,
  message,
  onRetry,
  retryLabel = 'Recargar datos',
}) => {
  const isWarning = status === 403 || status === 409;
  const heading =
    status && es.httpErrors[status]
      ? `HTTP ${status}`
      : 'Error';
  const detail =
    message || (status ? es.httpErrors[status] : undefined) || es.httpErrors.default;

  return (
    <div
      className={`inline-alert ${isWarning ? 'inline-alert-warning' : 'inline-alert-error'}`}
      role="alert"
      style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        gap: '12px',
        flexWrap: 'wrap',
        marginBottom: '12px',
      }}
    >
      <div style={{ display: 'flex', alignItems: 'center', gap: '8px', minWidth: 0 }}>
        <AlertIcon size={15} />
        <span>
          <strong className="mono">{heading}</strong>: {detail}
        </span>
      </div>
      {onRetry && (
        <button type="button" className="btn btn-sm" onClick={onRetry}>
          <RefreshIcon size={12} />
          <span>{retryLabel}</span>
        </button>
      )}
    </div>
  );
};
