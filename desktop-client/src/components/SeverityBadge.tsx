import React from 'react';
import type { CvssSeverity } from '../types/api';

interface SeverityBadgeProps {
  severity: CvssSeverity;
  score?: number;
  version?: '3.1' | '4.0';
}

const DEFAULT_RANGE_BY_SEVERITY: Record<CvssSeverity, string> = {
  CRITICAL: '9.0–10.0',
  HIGH: '7.0–8.9',
  MEDIUM: '4.0–6.9',
  LOW: '0.1–3.9',
  NONE: '0.0',
};

/**
 * WCAG 2.1 AA compliant severity indicator.
 * Never relies on color alone: always displays SVG icon + text label + numeric CVSS metric.
 */
export const SeverityBadge: React.FC<SeverityBadgeProps> = ({
  severity,
  score,
  version,
}) => {
  const renderIcon = () => {
    const common = {
      width: 11,
      height: 11,
      viewBox: '0 0 16 16',
      'aria-hidden': true as const,
      fill: 'none',
      stroke: 'currentColor',
      strokeWidth: 1.75,
      strokeLinecap: 'round' as const,
      strokeLinejoin: 'round' as const,
    };

    switch (severity) {
      case 'CRITICAL':
        return (
          <svg {...common}>
            <path d="M8 1.5 14.5 8 8 14.5 1.5 8Z" />
            <path d="M8 5.2v3.3" />
            <path d="M8 10.8h.01" />
          </svg>
        );
      case 'HIGH':
        return (
          <svg {...common}>
            <path d="M8 2 14.5 13.5h-13Z" />
            <path d="M8 6.5v3" />
          </svg>
        );
      case 'MEDIUM':
        return (
          <svg {...common}>
            <rect x="2.5" y="2.5" width="11" height="11" rx="1" />
            <path d="M5.5 8h5" />
          </svg>
        );
      case 'LOW':
        return (
          <svg {...common}>
            <circle cx="8" cy="8" r="5.5" />
            <path d="m5.6 8.2 1.6 1.6 3.2-3.3" />
          </svg>
        );
      default:
        return (
          <svg {...common}>
            <circle cx="8" cy="8" r="5.5" />
          </svg>
        );
    }
  };

  const numericDisplay =
    score !== undefined && Number.isFinite(score)
      ? score.toFixed(1)
      : DEFAULT_RANGE_BY_SEVERITY[severity];

  const ariaDescription = `Severidad ${severity}, CVSS ${version ? `v${version} ` : ''}${numericDisplay}`;

  return (
    <span
      className={`badge badge-sev-${severity}`}
      role="status"
      aria-label={ariaDescription}
    >
      {renderIcon()}
      <span>{severity}</span>
      <span className="badge-score-sep" aria-hidden="true">
        |
      </span>
      <span className="mono">{numericDisplay}</span>
    </span>
  );
};
