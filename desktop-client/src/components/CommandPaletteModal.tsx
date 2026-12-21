import React, { useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { apiService } from '../services/apiClient';
import { demoStore } from '../services/demoStore';
import type { IctProviderDTO, VulnerabilitySummaryDTO } from '../types/api';
import { SearchIcon } from './icons/SvgIcons';

interface CommandPaletteModalProps {
  isOpen: boolean;
  onClose: () => void;
  onToggleTheme: () => void;
}

interface PaletteEntry {
  id: string;
  title: string;
  subtitle: string;
  kind: string;
  action: () => void;
}

export const CommandPaletteModal: React.FC<CommandPaletteModalProps> = ({
  isOpen,
  onClose,
  onToggleTheme,
}) => {
  const { dataMode, activeRole } = useAuth();
  const navigate = useNavigate();
  const inputRef = useRef<HTMLInputElement | null>(null);

  const [query, setQuery] = useState('');
  const [activeIdx, setActiveIdx] = useState(0);
  const [vulns, setVulns] = useState<VulnerabilitySummaryDTO[]>([]);
  const [providers, setProviders] = useState<IctProviderDTO[]>([]);

  useEffect(() => {
    if (!isOpen) return;
    setQuery('');
    setActiveIdx(0);
    window.setTimeout(() => inputRef.current?.focus(), 0);

    const loadIndex = async () => {
      try {
        if (dataMode === 'live') {
          const [vRes, pRes] = await Promise.all([
            apiService.getVulnerabilities({ page: 0, size: 30 }),
            apiService.getProviders(),
          ]);
          setVulns(vRes.content);
          setProviders(pRes);
        } else {
          setVulns(demoStore.getVulnerabilities({ page: 0, size: 30 }).content);
          setProviders(demoStore.getProviders());
        }
      } catch {
        setVulns(demoStore.getVulnerabilities({ page: 0, size: 30 }).content);
        setProviders(demoStore.getProviders());
      }
    };
    void loadIndex();
  }, [isOpen, dataMode]);

  const entries = useMemo<PaletteEntry[]>(() => {
    const canWrite = activeRole === 'ADMIN' || activeRole === 'ANALYST';
    const isAdmin = activeRole === 'ADMIN';

    const quickActions: PaletteEntry[] = [
      {
        id: 'act-dashboard',
        title: 'Dashboard',
        subtitle: 'KPIs operativos, distribución CVSS y cumplimiento DORA',
        kind: 'Vista',
        action: () => navigate('/dashboard'),
      },
      {
        id: 'act-ai',
        title: 'AI Assistant',
        subtitle: 'Asistente defensivo de mitigación y resumen ejecutivo',
        kind: 'Vista',
        action: () => navigate('/ai-assistant'),
      },
      {
        id: 'act-vulns',
        title: 'Vulnerabilidades',
        subtitle: 'Tabla paginada CVSS v3.1 y v4.0 con filtros',
        kind: 'Triaje',
        action: () => navigate('/vulnerabilities'),
      },
      ...(canWrite
        ? [
            {
              id: 'act-new-cve',
              title: 'Nueva vulnerabilidad',
              subtitle: 'Registrar hallazgo con validación CVSS en vivo',
              kind: 'Acción',
              action: () => navigate('/vulnerabilities?action=new'),
            },
            {
              id: 'act-ops',
              title: 'Ops & Procesos',
              subtitle: 'Importación JSON ACID, exportación ProcessBuilder y validador CVSS',
              kind: 'Operaciones',
              action: () => navigate('/ops'),
            },
          ]
        : []),
      {
        id: 'act-providers',
        title: 'Proveedores DORA',
        subtitle: 'Riesgo contractual Cap. V y estado AT_RISK',
        kind: 'Triaje',
        action: () => navigate('/providers'),
      },
      {
        id: 'act-messages',
        title: 'Mensajes',
        subtitle: 'Canal en tiempo real (WebSocket TCP) vinculado a VFU/CVE',
        kind: 'Triaje',
        action: () => navigate('/messages'),
      },
      {
        id: 'act-assets',
        title: 'Activos',
        subtitle: 'Inventario tecnológico vinculado a proveedores TIC',
        kind: 'Explorar',
        action: () => navigate('/assets'),
      },
      {
        id: 'act-impact',
        title: 'Mapa de Impacto',
        subtitle: 'Relación Proveedor TIC -> Activos -> Vulnerabilidades',
        kind: 'Explorar',
        action: () => navigate('/impact-map'),
      },
      ...(isAdmin
        ? [
            {
              id: 'act-audit',
              title: 'Auditoría',
              subtitle: 'Registro cronológico inmutable de audit_logs',
              kind: 'Admin',
              action: () => navigate('/audit'),
            },
            {
              id: 'act-users',
              title: 'Usuarios y Roles',
              subtitle: 'Gestión de cuentas RBAC y estado de activación',
              kind: 'Admin',
              action: () => navigate('/users'),
            },
          ]
        : []),
      {
        id: 'act-settings',
        title: 'Ajustes',
        subtitle: 'Perfil RBAC, tema visual y sesión JWT',
        kind: 'Config',
        action: () => navigate('/settings'),
      },
      {
        id: 'act-theme',
        title: 'Alternar tema (Oscuro / Claro)',
        subtitle: 'Cambiar paleta OLED / Claro con contraste WCAG 2.1 AA',
        kind: 'Preferencia',
        action: () => onToggleTheme(),
      },
    ];

    const vulnEntries: PaletteEntry[] = vulns.map((v) => ({
      id: `vuln-${v.id}`,
      title: `${v.internalCode} · ${v.title}`,
      subtitle: `${v.cveId ?? 'Sin CVE'} · CVSS ${v.cvssScore.toFixed(1)} (${v.severity}) · ${v.status}`,
      kind: 'CVE',
      action: () =>
        navigate(`/vulnerabilities?search=${encodeURIComponent(v.internalCode)}`),
    }));

    const providerEntries: PaletteEntry[] = providers.map((p) => ({
      id: `prov-${p.id}`,
      title: `${p.providerCode} · ${p.name}`,
      subtitle: `DORA: ${p.doraRiskStatus} · Revisión ${p.reviewDate} · SLA ${p.slaAvailabilityPct}%`,
      kind: 'Proveedor',
      action: () => navigate('/providers'),
    }));

    const all = [...quickActions, ...vulnEntries, ...providerEntries];
    const q = query.trim().toLowerCase();
    if (!q) return all.slice(0, 10);

    return all
      .filter(
        (item) =>
          item.title.toLowerCase().includes(q) ||
          item.subtitle.toLowerCase().includes(q) ||
          item.kind.toLowerCase().includes(q)
      )
      .slice(0, 14);
  }, [query, vulns, providers, activeRole, navigate, onToggleTheme]);

  useEffect(() => {
    setActiveIdx(0);
  }, [query]);

  if (!isOpen) return null;

  const executeEntry = (entry: PaletteEntry | undefined) => {
    if (!entry) return;
    entry.action();
    onClose();
  };

  return (
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div
        className="cmd-dialog"
        role="dialog"
        aria-modal="true"
        aria-label="Búsqueda rápida y paleta de comandos"
      >
        <div className="cmd-input-row">
          <span style={{ color: 'var(--ink-muted)', display: 'inline-flex' }}>
            <SearchIcon size={16} />
          </span>
          <input
            ref={inputRef}
            type="search"
            className="cmd-input"
            placeholder="Ir a vista, VFU-0012, CVE o HostingSur..."
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Escape') {
                e.preventDefault();
                onClose();
              } else if (e.key === 'ArrowDown') {
                e.preventDefault();
                setActiveIdx((i) => Math.min(entries.length - 1, i + 1));
              } else if (e.key === 'ArrowUp') {
                e.preventDefault();
                setActiveIdx((i) => Math.max(0, i - 1));
              } else if (e.key === 'Enter') {
                e.preventDefault();
                executeEntry(entries[activeIdx]);
              }
            }}
          />
          <button type="button" className="btn btn-sm" onClick={onClose}>
            Esc
          </button>
        </div>

        <div
          className="cmd-results"
          role="listbox"
          aria-label="Resultados de búsqueda"
        >
          {entries.length === 0 ? (
            <div
              style={{
                padding: '16px',
                textAlign: 'center',
                color: 'var(--ink-muted)',
                fontSize: '0.82rem',
              }}
            >
              No hay coincidencias para «{query}».
            </div>
          ) : (
            entries.map((entry, idx) => (
              <button
                key={entry.id}
                type="button"
                role="option"
                aria-selected={idx === activeIdx}
                className={`cmd-item ${
                  idx === activeIdx ? 'cmd-item-active' : ''
                }`}
                onMouseEnter={() => setActiveIdx(idx)}
                onClick={() => executeEntry(entry)}
              >
                <div style={{ minWidth: 0 }}>
                  <div
                    style={{
                      fontWeight: 500,
                      fontSize: '0.84rem',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                      whiteSpace: 'nowrap',
                    }}
                  >
                    {entry.title}
                  </div>
                  <div
                    style={{
                      fontSize: '0.73rem',
                      color: 'var(--ink-muted)',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                      whiteSpace: 'nowrap',
                    }}
                  >
                    {entry.subtitle}
                  </div>
                </div>
                <span className="cmd-item-kind">{entry.kind}</span>
              </button>
            ))
          )}
        </div>
      </div>
    </div>
  );
};
