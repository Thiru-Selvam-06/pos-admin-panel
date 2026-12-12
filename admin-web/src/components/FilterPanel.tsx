import { useState, type ChangeEvent } from 'react';

export type FilterType = 'text' | 'select' | 'date' | 'number' | 'daterange';

export interface FilterOption {
  value: string;
  label: string;
}

export interface Filter {
  key: string;
  label: string;
  type: FilterType;
  options?: FilterOption[];
  placeholder?: string;
  min?: number;
  max?: number;
}

export interface FilterPanelProps {
  filters: Filter[];
  values: Record<string, any>;
  onChange: (key: string, value: any) => void;
  onClear: () => void;
  className?: string;
}

export function FilterPanel({
  filters,
  values,
  onChange,
  onClear,
  className = '',
}: FilterPanelProps): React.JSX.Element {
  const [expanded, setExpanded] = useState(true);
  const hasActiveFilters = Object.values(values).some(v => v !== '' && v !== undefined && v !== null);

  const handleChange = (key: string, value: any) => {
    onChange(key, value);
  };

  const handleDateRangeChange = (key: string, which: 'start' | 'end', value: string) => {
    const current = values[key] || { start: '', end: '' };
    onChange(key, { ...current, [which]: value });
  };

  const renderFilter = (filter: Filter) => {
    const value = values[filter.key];
    const isDateRange = filter.type === 'daterange';
    const startValue = isDateRange ? (value?.start || '') : (value || '');
    const endValue = isDateRange ? (value?.end || '') : '';

    const fieldId = `filter-field-${filter.key}`;

    switch (filter.type) {
      case 'select': {
        const hasDefaultAll = filter.options?.some(
          (opt) => opt.value === '' || opt.value === 'ALL',
        );
        return (
          <div className="filter-item" key={filter.key}>
            <label htmlFor={fieldId}>{filter.label}</label>
            <select
              id={fieldId}
              name={filter.key}
              value={startValue}
              onChange={(e: ChangeEvent<HTMLSelectElement>) => handleChange(filter.key, e.target.value)}
            >
              {!hasDefaultAll ? <option value="">All</option> : null}
              {filter.options?.map(opt => (
                <option key={opt.value} value={opt.value}>{opt.label}</option>
              ))}
            </select>
          </div>
        );
      }

      case 'date':
        return (
          <div className="filter-item" key={filter.key}>
            <label htmlFor={fieldId}>{filter.label}</label>
            <input
              id={fieldId}
              name={filter.key}
              type="date"
              value={startValue}
              onChange={(e: ChangeEvent<HTMLInputElement>) => handleChange(filter.key, e.target.value)}
            />
          </div>
        );

      case 'daterange':
        return (
          <div className="filter-item filter-item-daterange" key={filter.key}>
            <label htmlFor={`${fieldId}-start`}>{filter.label}</label>
            <div className="date-range-inputs">
              <input
                id={`${fieldId}-start`}
                name={`${filter.key}Start`}
                aria-label={`${filter.label} start`}
                type="date"
                placeholder="From"
                value={startValue}
                onChange={(e: ChangeEvent<HTMLInputElement>) => handleDateRangeChange(filter.key, 'start', e.target.value)}
              />
              <span>to</span>
              <input
                id={`${fieldId}-end`}
                name={`${filter.key}End`}
                aria-label={`${filter.label} end`}
                type="date"
                placeholder="To"
                value={endValue}
                onChange={(e: ChangeEvent<HTMLInputElement>) => handleDateRangeChange(filter.key, 'end', e.target.value)}
              />
            </div>
          </div>
        );

      case 'number':
        return (
          <div className="filter-item filter-item-number" key={filter.key}>
            <label htmlFor={`${fieldId}-min`}>{filter.label}</label>
            <div className="number-range-inputs">
              <input
                id={`${fieldId}-min`}
                name={`${filter.key}Min`}
                aria-label={`${filter.label} minimum`}
                type="number"
                placeholder="Min"
                min={filter.min}
                max={filter.max}
                value={startValue}
                onChange={(e: ChangeEvent<HTMLInputElement>) => handleDateRangeChange(filter.key, 'start', e.target.value)}
              />
              <span>to</span>
              <input
                id={`${fieldId}-max`}
                name={`${filter.key}Max`}
                aria-label={`${filter.label} maximum`}
                type="number"
                placeholder="Max"
                min={filter.min}
                max={filter.max}
                value={endValue}
                onChange={(e: ChangeEvent<HTMLInputElement>) => handleDateRangeChange(filter.key, 'end', e.target.value)}
              />
            </div>
          </div>
        );

      default: // text
        return (
          <div className="filter-item" key={filter.key}>
            <label htmlFor={fieldId}>{filter.label}</label>
            <input
              id={fieldId}
              name={filter.key}
              type="text"
              placeholder={filter.placeholder || 'Search...'}
              value={startValue}
              onChange={(e: ChangeEvent<HTMLInputElement>) => handleChange(filter.key, e.target.value)}
            />
          </div>
        );
    }
  };

  return (
    <div className={`filter-panel ${className} ${hasActiveFilters ? 'has-filters' : ''} ${expanded ? 'expanded' : 'collapsed'}`}>
      <button
        className="filter-panel-toggle"
        onClick={() => setExpanded(!expanded)}
        aria-expanded={expanded}
        aria-label={expanded ? 'Collapse filters' : 'Expand filters'}
      >
        <span>Filters</span>
        <span className="filter-badge" aria-hidden="true">
          {Object.keys(values).filter(k => values[k] !== '' && values[k] !== undefined && values[k] !== null &&
            !(typeof values[k] === 'object' && values[k].start === '' && values[k].end === '')).length}
        </span>
        <span className="toggle-icon">{expanded ? '▲' : '▼'}</span>
      </button>

      {expanded && (
        <div className="filter-panel-content">
          <div className="filter-grid">
            {filters.map(renderFilter)}
          </div>
          <div className="filter-actions">
            <button className="button button-secondary" onClick={onClear} disabled={!hasActiveFilters}>
              Clear filters
            </button>
          </div>
        </div>
      )}
    </div>
  );
}

export function useFilters(initialValues: Record<string, any> = {}) {
  const [values, setValues] = useState<Record<string, any>>(initialValues);

  const setFilter = (key: string, value: any) => {
    setValues(prev => ({ ...prev, [key]: value }));
  };

  const clearFilters = () => {
    setValues({});
  };

  const clearFilter = (key: string) => {
    setValues(prev => {
      const next = { ...prev };
      delete next[key];
      return next;
    });
  };

  return { values, setFilter, clearFilters, clearFilter };
}