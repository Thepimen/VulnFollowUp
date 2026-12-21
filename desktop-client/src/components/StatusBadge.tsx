import React from 'react';
import type { DoraRiskStatus, VulnerabilityStatus } from '../types/api';
import { AlertIcon, CheckIcon, ClockIcon, LockIcon } from './icons/SvgIcons';

interface StatusBadgeProps {
  status: VulnerabilityStatus;
}

export const StatusBadge: React.FC<StatusBadgeProps> = ({ status }) => {
  const getVariant = () => {
    switch (status) {
      case 'ABIERTA':
        return {
          className: 'badge badge-status-open',
          icon: <AlertIcon size={11} />,
        };
      case 'PENDIENTE DE REMEDIACIÓN':
        return {
          className: 'badge badge-status-pending',
          icon: <ClockIcon size={11} />,
        };
      case 'RESUELTA':
        return {
          className: 'badge badge-status-resolved',
          icon: <CheckIcon size={11} />,
        };
      case 'CERRADA':
      default:
        return {
          className: 'badge badge-status-closed',
          icon: <LockIcon size={11} />,
        };
    }
  };

  const { className, icon } = getVariant();

  return (
    <span className={className} role="status" aria-label={`Estado: ${status}`}>
      {icon}
      <span>{status}</span>
    </span>
  );
};

interface DoraRiskBadgeProps {
  riskStatus: DoraRiskStatus;
}

export const DoraRiskBadge: React.FC<DoraRiskBadgeProps> = ({ riskStatus }) => {
  const isAtRisk = riskStatus === 'AT_RISK';
  return (
    <span
      className={`badge ${isAtRisk ? 'badge-sev-CRITICAL' : 'badge-status-resolved'}`}
      role="status"
      aria-label={`Estado DORA del proveedor: ${isAtRisk ? 'EN RIESGO (AT_RISK)' : 'CONFORME (COMPLIANT)'}`}
    >
      {isAtRisk ? <AlertIcon size={11} /> : <CheckIcon size={11} />}
      <span>{isAtRisk ? 'EN RIESGO · AT_RISK' : 'CONFORME · COMPLIANT'}</span>
    </span>
  );
};
