import type React from 'react';

export function toLocalDateTimeInput(input?: string | Date | number | null): string {
  const date = input instanceof Date ? input : input ? new Date(input) : new Date();
  if (Number.isNaN(date.getTime())) return '';
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export function defaultScheduleWindow(durationMinutes = 2): { startLocal: string; endLocal: string } {
  const start = new Date();
  start.setSeconds(0, 0);
  const end = new Date(start.getTime() + durationMinutes * 60_000);
  return {
    startLocal: toLocalDateTimeInput(start),
    endLocal: toLocalDateTimeInput(end),
  };
}

export function formatScheduleDuration(startInput: string | number, endInput: string | number): string {
  const startMs = typeof startInput === 'number' ? startInput : new Date(startInput).getTime();
  const endMs = typeof endInput === 'number' ? endInput : new Date(endInput).getTime();
  if (!Number.isFinite(startMs) || !Number.isFinite(endMs) || endMs <= startMs) return '';
  const totalMinutes = Math.round((endMs - startMs) / 60_000);
  if (totalMinutes < 60) {
    return `${Math.max(1, totalMinutes)} min(s)`;
  }
  const hours = Math.floor(totalMinutes / 60);
  const mins = totalMinutes % 60;
  if (hours < 24) {
    return mins > 0 ? `${hours} hr(s) ${mins} min(s)` : `${hours} hr(s)`;
  }
  const days = Math.floor(hours / 24);
  const remHours = hours % 24;
  return remHours > 0 ? `${days} day(s) ${remHours} hr(s)` : `${days} day(s)`;
}

export function validateScheduleWindow(
  enabled: boolean,
  startLocal: string,
  endLocal: string,
): {
  valid: boolean;
  startIso?: string;
  endIso?: string;
  durationMinutes?: number;
  error?: string;
} {
  if (!enabled) {
    return { valid: true };
  }
  if (!startLocal || !endLocal) {
    return { valid: false, error: 'Both Start Time and End Time are required when schedule time is enabled.' };
  }
  const startMs = new Date(startLocal).getTime();
  const endMs = new Date(endLocal).getTime();
  if (!Number.isFinite(startMs) || !Number.isFinite(endMs)) {
    return { valid: false, error: 'Invalid Start Time or End Time.' };
  }
  if (endMs <= startMs) {
    return { valid: false, error: 'End Time must be strictly after Start Time.' };
  }
  return {
    valid: true,
    startIso: new Date(startMs).toISOString(),
    endIso: new Date(endMs).toISOString(),
    durationMinutes: Math.max(1, Math.round((endMs - startMs) / 60_000)),
  };
}

export function ScheduleTimePicker({
  enabled,
  startLocal,
  endLocal,
  onToggle,
  onChangeStart,
  onChangeEnd,
  label = 'Exact Start & End Time Schedule (Optional)',
}: {
  enabled: boolean;
  startLocal: string;
  endLocal: string;
  onToggle: (nextEnabled: boolean) => void;
  onChangeStart: (nextStart: string) => void;
  onChangeEnd: (nextEnd: string) => void;
  label?: string;
}): React.JSX.Element {
  const applyPresetMinutes = (minutes: number) => {
    const startMs = startLocal ? new Date(startLocal).getTime() : Date.now();
    const baseMs = Number.isFinite(startMs) ? startMs : Date.now();
    const roundedStart = new Date(baseMs);
    roundedStart.setSeconds(0, 0);
    const end = new Date(roundedStart.getTime() + minutes * 60_000);
    onChangeStart(toLocalDateTimeInput(roundedStart));
    onChangeEnd(toLocalDateTimeInput(end));
  };

  const resetStartToNow = () => {
    const { startLocal: nowStr, endLocal: endStr } = defaultScheduleWindow(2);
    const prevStartMs = startLocal ? new Date(startLocal).getTime() : NaN;
    const prevEndMs = endLocal ? new Date(endLocal).getTime() : NaN;
    onChangeStart(nowStr);
    if (Number.isFinite(prevStartMs) && Number.isFinite(prevEndMs) && prevEndMs > prevStartMs) {
      const diffMs = prevEndMs - prevStartMs;
      onChangeEnd(toLocalDateTimeInput(new Date(new Date(nowStr).getTime() + diffMs)));
    } else {
      onChangeEnd(endStr);
    }
  };

  const validation = validateScheduleWindow(enabled, startLocal, endLocal);
  const summary = enabled && validation.valid && validation.startIso && validation.endIso
    ? formatScheduleDuration(validation.startIso, validation.endIso)
    : '';

  return (
    <div className="form-field full">
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '0.5rem', flexWrap: 'wrap' }}>
        <span style={{ fontSize: 'var(--font-size-xs)', fontWeight: 600 }}>{label}</span>
        <button
          type="button"
          className={`button ${enabled ? 'button-primary' : 'button-secondary'}`}
          onClick={() => onToggle(!enabled)}
          data-testid="toggle-schedule-time-button"
        >
          {enabled ? '🕒 Exact Time Schedule: ON (Click to disable)' : '🕒 Set Exact Start & End Time'}
        </button>
      </div>

      {enabled ? (
        <div
          style={{
            marginTop: '0.5rem',
            padding: '0.75rem',
            borderRadius: 'var(--radius-md)',
            border: '1px solid var(--color-border)',
            backgroundColor: 'var(--color-canvas)',
            display: 'flex',
            flexDirection: 'column',
            gap: '0.75rem',
          }}
        >
          <div className="form-grid">
            <div className="form-field">
              <label htmlFor="schedule-start-time">Start Date &amp; Time</label>
              <input
                id="schedule-start-time"
                type="datetime-local"
                value={startLocal}
                onChange={(e) => onChangeStart(e.target.value)}
              />
            </div>
            <div className="form-field">
              <label htmlFor="schedule-end-time">End Date &amp; Time</label>
              <input
                id="schedule-end-time"
                type="datetime-local"
                value={endLocal}
                onChange={(e) => onChangeEnd(e.target.value)}
              />
            </div>
          </div>

          <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap', alignItems: 'center' }}>
            <small className="muted" style={{ marginRight: '0.25rem' }}>Quick test window:</small>
            <button type="button" className="button button-secondary" style={{ padding: '4px 10px', fontSize: '0.75rem' }} onClick={resetStartToNow}>
              Start Now
            </button>
            <button type="button" className="button button-secondary" style={{ padding: '4px 10px', fontSize: '0.75rem' }} onClick={() => applyPresetMinutes(2)}>
              +2 mins
            </button>
            <button type="button" className="button button-secondary" style={{ padding: '4px 10px', fontSize: '0.75rem' }} onClick={() => applyPresetMinutes(5)}>
              +5 mins
            </button>
            <button type="button" className="button button-secondary" style={{ padding: '4px 10px', fontSize: '0.75rem' }} onClick={() => applyPresetMinutes(15)}>
              +15 mins
            </button>
            <button type="button" className="button button-secondary" style={{ padding: '4px 10px', fontSize: '0.75rem' }} onClick={() => applyPresetMinutes(60)}>
              +1 hour
            </button>
            {summary ? (
              <span className="status-badge green-tag" style={{ marginLeft: 'auto' }}>
                Duration: {summary}
              </span>
            ) : null}
          </div>

          {!validation.valid && validation.error ? (
            <div className="field-error" role="alert">
              {validation.error}
            </div>
          ) : (
            <small className="muted">
              Optional: schedule a future activation time or short test expiry (e.g., 14:44 start → 14:46 end expires in 2 mins).
            </small>
          )}
        </div>
      ) : (
        <small className="muted">
          Optional: click &ldquo;Set Exact Start &amp; End Time&rdquo; to schedule activation or test minute-level expiry (e.g., 2 minutes).
        </small>
      )}
    </div>
  );
}
