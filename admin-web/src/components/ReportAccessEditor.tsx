import { useId } from 'react';
import { reportLabels, resolveReports } from '../../../functions/src/lib/report-policy';
import './pos-controls.css';

type Caps = Record<string, boolean | number | string>;
const reports = 'pos.reports';
const sections = [
  'overview.key_reports', 'sales_customers', 'finance_accounting', 'inventory_purchases', 'business_operations',
].map(section => reports + '.' + section);

export function ReportAccessEditor({ plan, values, onChange, business = false }: {
  plan: Caps; values: Caps; onChange: (values: Caps) => void; business?: boolean;
}) {
  const id = useId();
  const effective = resolveReports(business ? plan : values, business ? values : {});
  const setAccess = (key: string, value?: boolean) => {
    const next = { ...values };
    if (value === undefined) delete next[key];
    else next[key] = value;
    onChange(next);
  };

  function switchRow(key: string) {
    const { allowed } = effective[key];
    const label = reportLabels[key];
    return <div className="pos-switch-row" key={key}>
      <div>
        <label htmlFor={id + key}>{label}</label>
        <small>{allowed ? 'Allowed' : 'Restricted'}{values[key] === undefined && business ? ' · Inherited' : ''}</small>
      </div>
      {values[key] !== undefined && <button className="text-action pos-inherit" type="button"
        aria-label={'Reset ' + label + ' to inherited access'} onClick={() => setAccess(key)}>
        {business ? 'Reset' : 'Clear'}
      </button>}
      <input id={id + key} className="pos-switch" type="checkbox" role="switch" checked={allowed}
        aria-describedby={id + key + '-reason'} onChange={() => setAccess(key, !allowed)}
        disabled={key !== reports && (!effective[reports].allowed ||
          (key.endsWith('key_reports') && !effective[reports + '.overview'].allowed))} />
      <span className="sr-only" id={id + key + '-reason'}>{effective[key].reason}</span>
    </div>;
  }

  function advancedRow(key: string): React.JSX.Element {
    const children = Object.keys(reportLabels).filter(k => k.slice(0, k.lastIndexOf('.')) === key);
    return <div key={key} className="pos-advanced-row">
      <label className="form-field">
        {reportLabels[key]}
        <select aria-label={'Access to ' + reportLabels[key]} value={String(values[key] ?? 'inherit')}
          onChange={event => setAccess(key, event.target.value === 'inherit' ? undefined : event.target.value === 'true')}>
          <option value="inherit">Inherit</option>
          <option value="true">Allow</option><option value="false">Restrict</option>
        </select>
        <small>{effective[key].reason}</small>
      </label>
      {children.length > 0 && <details><summary>{reportLabels[key]} settings</summary>{children.map(advancedRow)}</details>}
    </div>;
  }

  return <fieldset className="pos-report-access">
    <legend>Android report access</legend>
    {switchRow(reports)}
    <div className="pos-section-switches">{sections.map(switchRow)}</div>
    <details className="pos-technical">
      <summary>Individual report settings</summary>
      {Object.keys(reportLabels).filter(key => key.slice(0, key.lastIndexOf('.')) === reports).map(advancedRow)}
    </details>
  </fieldset>;
}
