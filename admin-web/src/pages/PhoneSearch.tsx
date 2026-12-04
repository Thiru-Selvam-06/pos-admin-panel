import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getBusiness, searchSubscriptionByPhone } from '../lib/api-client';
import type { Business, Subscription } from '../types/api';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, Notice, Panel } from '../components/ui';

const E164_REGEX = /^\+\d{10,15}$/;

export function PhoneSearch(): React.JSX.Element {
  const navigate = useNavigate();
  const [phoneNumber, setPhoneNumber] = useState('');
  const [searching, setSearching] = useState(false);
  const [searchedPhone, setSearchedPhone] = useState<string | null>(null);
  const [subscription, setSubscription] = useState<Subscription | null>(null);
  const [business, setBusiness] = useState<Business | null>(null);
  const [error, setError] = useState<string | null>(null);

  const handleSearch = async (event: React.FormEvent) => {
    event.preventDefault();
    const trimmed = phoneNumber.trim();

    if (!E164_REGEX.test(trimmed)) {
      setError('Phone number must start with + and contain 10–15 digits (e.g., +918072167070).');
      return;
    }

    setSearching(true);
    setError(null);
    setSubscription(null);
    setBusiness(null);
    setSearchedPhone(trimmed);

    try {
      const sub = await searchSubscriptionByPhone(trimmed);
      setSubscription(sub);

      if (sub?.businessId) {
        try {
          const biz = await getBusiness(sub.businessId);
          setBusiness(biz);
        } catch {
          // Business fetch is supplemental; show subscription even if business fetch fails.
        }
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Search failed.');
    } finally {
      setSearching(false);
    }
  };

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">CUSTOMER LOOKUP</div>
          <h1>Phone Search</h1>
          <p>Look up a business subscription by E.164 phone number.</p>
        </div>
      </div>

      <Panel
        title="Search by Phone Number"
        subtitle="Enter a full international phone number in E.164 format"
      >
        <div style={{ padding: 'var(--space-4)' }}>
          <form onSubmit={(e) => void handleSearch(e)}>
            <div style={{ display: 'flex', gap: 'var(--space-3)', flexWrap: 'wrap', alignItems: 'flex-end' }}>
              <div className="form-field" style={{ flex: 1, minWidth: '240px' }}>
                <label htmlFor="phone-search-input">
                  Phone Number (E.164) <b>*</b>
                </label>
                <input
                  id="phone-search-input"
                  type="tel"
                  value={phoneNumber}
                  onChange={(e) => setPhoneNumber(e.target.value)}
                  placeholder="+918072167070"
                  disabled={searching}
                  required
                />
                <small className="muted">Must start with + and contain 10–15 digits.</small>
              </div>
              <button
                type="submit"
                className="button button-primary"
                disabled={searching}
                style={{ marginBottom: '1.25rem' }}
              >
                {searching ? 'Searching…' : 'Search'}
              </button>
            </div>
          </form>

          {error ? (
            <div className="field-error" role="alert" style={{ marginTop: 'var(--space-3)' }}>
              {error}
            </div>
          ) : null}

          <Notice>
            Phone numbers are hashed server-side for privacy. Plaintext numbers are never stored in the phone lookup index.
          </Notice>
        </div>
      </Panel>

      {searchedPhone && !searching && !error ? (
        <div style={{ marginTop: 'var(--space-4)' }}>
          {subscription ? (
            <Panel
              title="Matching Subscription"
              subtitle={`Found match for ${searchedPhone}`}
              action={
                <button
                  className="button button-primary"
                  onClick={() => navigate(`/businesses/${subscription.businessId}`)}
                >
                  Open Business Details
                </button>
              }
            >
              <div className="form-grid" style={{ padding: 'var(--space-4)' }}>
                <div className="form-field">
                  <label>Business Name</label>
                  <strong>{business?.name ?? '—'}</strong>
                </div>
                <div className="form-field">
                  <label>Owner Email</label>
                  <span>{business?.ownerEmail ?? '—'}</span>
                </div>
                <div className="form-field">
                  <label>Business Status</label>
                  <span>{business ? <Badge value={business.status} /> : '—'}</span>
                </div>
                <div className="form-field">
                  <label>Business ID</label>
                  <code>{subscription.businessId}</code>
                </div>
                <div className="form-field">
                  <label>Plan</label>
                  <strong>{subscription.planId} (v{subscription.planVersion})</strong>
                </div>
                <div className="form-field">
                  <label>Subscription Status</label>
                  <span><Badge value={subscription.status} /></span>
                </div>
                <div className="form-field">
                  <label>Start Date</label>
                  <span>
                    {subscription.startsAt
                      ? formatDate(new Date(subscription.startsAt).getTime(), reportingTimeZone)
                      : '—'}
                  </span>
                </div>
                <div className="form-field">
                  <label>End Date</label>
                  <span>
                    {subscription.expiresAt
                      ? formatDate(new Date(subscription.expiresAt).getTime(), reportingTimeZone)
                      : '—'}
                  </span>
                </div>
              </div>
            </Panel>
          ) : (
            <Panel title="Search Result">
              <EmptyState
                title="No subscription found"
                message={`No subscription record is linked to ${searchedPhone}.`}
              />
            </Panel>
          )}
        </div>
      ) : null}
    </section>
  );
}
