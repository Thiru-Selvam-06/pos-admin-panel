import { useState, type ChangeEvent } from 'react';

export interface BulkAction {
  label: string;
  onClick: (selectedIds: string[]) => Promise<void> | void;
  variant?: 'primary' | 'secondary' | 'danger';
  disabled?: boolean;
  confirmMessage?: string;
}

export interface BulkActionsBarProps {
  selectedIds: string[];
  actions: BulkAction[];
  onCancel: () => void;
  className?: string;
}

export function BulkActionsBar({
  selectedIds,
  actions,
  onCancel,
  className = '',
}: BulkActionsBarProps): React.JSX.Element {
  const selectedCount = selectedIds.length;
  if (selectedCount === 0) return <></>;

  const [confirmAction, setConfirmAction] = useState<BulkAction | null>(null);

  const handleActionClick = (action: BulkAction) => {
    if (action.confirmMessage) {
      setConfirmAction(action);
    } else {
      // Will be handled by parent through selectedIds
    }
  };

  const handleConfirm = () => {
    if (confirmAction) {
      confirmAction.onClick(selectedIds);
      setConfirmAction(null);
    }
  };

  const handleCancel = () => {
    setConfirmAction(null);
  };

  return (
    <>
      <div className={`bulk-actions-bar ${className}`}>
        <span className="bulk-count">
          {selectedCount} {selectedCount === 1 ? 'item' : 'items'} selected
        </span>
        <div className="bulk-actions">
          {actions.map((action, index) => (
            <button
              key={index}
              className={`button ${action.variant === 'danger' ? 'button-danger' : action.variant === 'secondary' ? 'button-secondary' : 'button-primary'}`}
              onClick={() => handleActionClick(action)}
              disabled={action.disabled}
            >
              {action.label}
            </button>
          ))}
          <button className="button button-secondary" onClick={onCancel}>Cancel</button>
        </div>
      </div>

      {confirmAction ? (
        <div className="modal-backdrop open" onClick={handleCancel}>
          <div className="modal" role="dialog" aria-modal="true" aria-label="Confirm action" onClick={e => e.stopPropagation()}>
            <div className="modal-head">
              <div>
                <div className="eyebrow">MARK OS ADMIN</div>
                <h2>Confirm Action</h2>
              </div>
              <button className="close-button" onClick={handleCancel} aria-label="Close">×</button>
            </div>
            <div className="modal-body">
              <p>{confirmAction.confirmMessage}</p>
              <p className="muted">This will affect {selectedCount} {selectedCount === 1 ? 'item' : 'items'}.</p>
            </div>
            <div className="modal-footer">
              <button className="button button-secondary" onClick={handleCancel}>Cancel</button>
              <button
                className={`button ${confirmAction.variant === 'danger' ? 'button-danger' : 'button-primary'}`}
                onClick={handleConfirm}
              >
                {confirmAction.label}
              </button>
            </div>
          </div>
        </div>
      ) : (
        <></>
      )}
    </>
  );
}

export function useBulkSelection<T>(getId: (item: T) => string) {
  const [selectedIds, setSelectedIds] = useState<string[]>([]);

  const toggleAll = (items: T[]) => {
    if (selectedIds.length === items.length) {
      setSelectedIds([]);
    } else {
      setSelectedIds(items.map(item => getId(item)));
    }
  };

  const toggleItem = (id: string) => {
    setSelectedIds(prev => prev.includes(id) ? prev.filter(i => i !== id) : [...prev, id]);
  };

  const isSelected = (id: string) => selectedIds.includes(id);

  const isAllSelected = (items: T[]) => items.length > 0 && selectedIds.length === items.length;

  const clearSelection = () => setSelectedIds([]);

  return {
    selectedIds,
    toggleAll,
    toggleItem,
    isSelected,
    isAllSelected,
    clearSelection,
    setSelectedIds,
  };
}

export function SelectionColumn<T extends { id: string }>({
  items,
  onToggleAll,
  onToggleItem,
  isAllSelected,
  isSelected,
}: {
  items: T[];
  onToggleAll: () => void;
  onToggleItem: (id: string, checked: boolean) => void;
  isAllSelected: boolean;
  isSelected: (id: string) => boolean;
}): React.JSX.Element {
  return (
    <>
      <th style={{ width: '48px' }}>
        <input
          type="checkbox"
          checked={isAllSelected}
          onChange={() => onToggleAll()}
          aria-label="Select all"
        />
      </th>
      {items.map(item => (
        <td key={item.id} style={{ width: '48px' }}>
          <input
            type="checkbox"
            checked={isSelected(item.id)}
            onChange={(e: ChangeEvent<HTMLInputElement>) => onToggleItem(item.id, e.target.checked)}
            aria-label={`Select ${item.id}`}
          />
        </td>
      ))}
    </>
  );
}