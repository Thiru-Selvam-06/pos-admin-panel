import { useState } from 'react';
import type { BusinessErrorLog } from '../types/api';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { CapabilityGate } from './CapabilityGate';
import { useToast } from './Toast';
import './pos-controls.css';

export function ErrorLogDetails({ error, onSaveNote }: {
  error: BusinessErrorLog;
  onSaveNote: (note: string) => Promise<void>;
}) {
  const [saving, setSaving] = useState(false);
  const toast = useToast();
  return <details className="pos-technical">
    <summary>{error.occurrences && error.occurrences > 1 ? `${error.occurrences} occurrences · Details` : 'Error details'}</summary>
    <p>Occurred {formatDate(error.occurredAt || error.createdAt, reportingTimeZone)}</p>
    {error.firstSeenAt && <p>First received {formatDate(error.firstSeenAt, reportingTimeZone)}</p>}
    {error.model && <p>{error.model}{error.androidVersion ? ` · Android ${error.androidVersion}` : ''}</p>}
    {error.stackTrace && <pre className="json-diff-block">{error.stackTrace}</pre>}
    {error.resolutionNote && <p>{error.resolutionNote}</p>}
    <CapabilityGate capability="biz.edit">
      <form onSubmit={async event => {
        event.preventDefault();
        const note = String(new FormData(event.currentTarget).get('note') || '');
        setSaving(true);
        try {
          await onSaveNote(note);
          toast.success('Support note saved');
        } catch (err) {
          toast.error(err instanceof Error ? err.message : 'Could not save the support note');
        } finally {
          setSaving(false);
        }
      }}>
        <label className="form-field">Support note
          <textarea name="note" maxLength={1000} defaultValue={error.resolutionNote || ''} />
        </label>
        <button className="button button-secondary" disabled={saving} type="submit">Save note</button>
      </form>
    </CapabilityGate>
  </details>;
}

export function ErrorLogPager({ hasPrevious, hasNext, busy, onPrevious, onNext }: {
  hasPrevious: boolean; hasNext: boolean; busy: boolean; onPrevious: () => void; onNext: () => void;
}) {
  if (!hasPrevious && !hasNext) return null;
  return <div className="pos-support-actions" aria-label="Error log pages">
    <button className="button button-secondary" disabled={!hasPrevious || busy} onClick={onPrevious}>Newer errors</button>
    <button className="button button-secondary" disabled={!hasNext || busy} onClick={onNext}>Older errors</button>
  </div>;
}
