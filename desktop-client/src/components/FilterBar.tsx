import React from 'react';
import { CloseIcon, SearchIcon } from './icons/SvgIcons';

export interface ActiveFilterChip {
  key: string;
  label: string;
  value: string;
  onRemove: () => void;
}

interface FilterBarProps {
  searchValue: string;
  onSearchChange: (value: string) => void;
  searchPlaceholder?: string;
  controls?: React.ReactNode;
  chips: ActiveFilterChip[];
  onClearAll?: () => void;
}

/**
 * SentinelOne-style compact filter toolbar with removable active filter chips.
 */
export const FilterBar: React.FC<FilterBarProps> = ({
  searchValue,
  onSearchChange,
  searchPlaceholder = 'Filtrar por código, CVE o término...',
  controls,
  chips,
  onClearAll,
}) => {
  return (
    <div className="s1-filter-bar" role="region" aria-label="Filtros de consulta">
      <div className="s1-filter-controls">
        <div className="s1-search-wrap">
          <span className="s1-search-icon">
            <SearchIcon size={14} />
          </span>
          <input
            type="search"
            className="s1-search-input"
            value={searchValue}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder={searchPlaceholder}
            aria-label={searchPlaceholder}
          />
        </div>
        {controls}
      </div>

      {chips.length > 0 && (
        <div className="s1-chips-row" aria-live="polite">
          {chips.map((chip) => (
            <span key={chip.key} className="s1-filter-chip">
              <span className="s1-filter-chip-label">{chip.label} =</span>
              <span>{chip.value}</span>
              <button
                type="button"
                className="s1-filter-chip-remove"
                onClick={chip.onRemove}
                aria-label={`Quitar filtro ${chip.label} igual a ${chip.value}`}
              >
                <CloseIcon size={11} />
              </button>
            </span>
          ))}
          {onClearAll && (
            <button type="button" className="s1-clear-link" onClick={onClearAll}>
              Limpiar todo
            </button>
          )}
        </div>
      )}
    </div>
  );
};
