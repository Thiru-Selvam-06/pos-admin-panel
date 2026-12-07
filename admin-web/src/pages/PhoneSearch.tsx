import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useBusinesses, useSubscriptions } from '../data/useAdminData';
import { getBusiness, searchSubscriptionByPhone } from '../lib/api-client';
import type { Business, PhoneSearchMatch, Subscription } from '../types/api';
import { formatBusinessLabel, formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, Notice, Panel } from '../components/ui';

function digitsOnly(value: string): string {
  return value.replace(/\D/g, '');
}

function phoneMatches(storedPhone: string | undefined, queryRaw: string, queryDigits: string): boolean {
  if (!queryDigits && !queryRaw) return true;
  if (!storedPhone) return false;
  if (storedPhone.toLowerCase().includes(queryRaw.toLowerCase())) return true;
  const storedDigits = digitsOnly(storedPhone);
  if (!storedDigits || !queryDigits) return false;
  if (storedDigits.includes(queryDigits)) return true;
  if (queryDigits.length >= 10 && storedDigits.endsWith(queryDigits.slice(-10))) return true;
  if (storedDigits.length >= 10 && queryDigits.endsWith(storedDigits.slice(-10))) return true;
  return false;
}

export function PhoneSearch(): React.JSX.Element {
  const navigate = useNavigate();
  const [phoneInput, setPhoneInput] = useState('');
  const [searching, setSearching] = useState(false);
  const [serverMatches, setServerMatches] = useState<PhoneSearchMatch[] | null>(null);
  const [searchedTerm, setSearchedTerm] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const businessesQuery = useBusinesses({ limit: 100 });
  const subscriptionsQuery = useSubscriptions({ limit: 100 });

  const subByBizId = useMemo(() => {
    const map = new Map<string, Subscription>();
    for (const s of subscriptionsQuery.data?.items ?? []) {
      map.set(s.businessId, s);
    }
    return map;
  }, [subscriptionsQuery.data?.items]);

  const trimmedQuery = phoneInput.trim();
  const queryDigits = digitsOnly(trimmedQuery);

  // Instant client-side business matching across both local (10-digit) and +E.164 stored phone formats
  const directoryMatches = useMemo(() => {
    const bizList = businessesQuery.data?.items ?? [];
    const list = !trimmedQuery
      ? bizList
      : bizList.filter((b) => phoneMatches(b.phone, trimmedQuery, queryDigits));

    return list.map((biz) => ({
      business: biz,
      subscription: subByBizId.get(biz.id),
    }));
  }, [businessesQuery.data?.items, trimmedQuery, queryDigits, subByBizId]);

  const handleSearch = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!trimmedQuery) {
      setServerMatches(null);
      setSearchedTerm(null);
      setError(null);
      return;
    }

    if (queryDigits.length < 4) {
      setError('Enter at least 4 digits (e.g., 8939889471 or +918939889471).');
      return;
    }

    setSearching(true);
    setError(null);
    setSearchedTerm(trimmedQuery);

    try {
      const res = await searchSubscriptionByPhone(trimmedQuery);
      if (res?.matches && res.matches.length > 0) {
        setServerMatches(res.matches);
      } else if (res) {
        let biz: Business | undefined = res.business;
        if (!biz && res.businessId) {
          try {
            biz = await getBusiness(res.businessId);
          } catch {
            // Optional fallback
          }
        }
        setServerMatches([
          {
            business: biz ?? {
              id: res.businessId,
              name: res.businessId,
              ownerEmail: '',
              phone: trimmedQuery,
              status: 'ACTIVE',
              createdAt: res.createdAt,
              updatedAt: res.updatedAt,
              createdBy: res.createdBy,
            },
            subscription: res,
          },
        ]);
      } else {
        setServerMatches([]);
      }
    } catch (err) {
      // Keep directoryMatches usable even if server call fails
      setError(err instanceof Error ? err.message : 'Search failed.');
    } finally {
      setSearching(false);
    }
  };

  // Combine live directoryMatches + any extra hash-indexed serverMatches without duplicates
  const combinedResults = useMemo(() => {
    const byBiz = new Map<string, { business: Business; subscription?: Subscription }>();
    for (const entry of directoryMatches) {
      byBiz.set(entry.business.id, entry);
    }
    if (searchedTerm === trimmedQuery && serverMatches) {
      for (const m of serverMatches) {
        if (!byBiz.has(m.business.id)) {
          byBiz.set(m.business.id, m);
        } else {
          const existing = byBiz.get(m.business.id)!;
          byBiz.set(m.business.id, {
            business: existing.business,
            subscription: existing.subscription ?? m.subscription,
          });
        }
      }
    }
    return Array.from(byBiz.values());
  }, [directoryMatches, serverMatches, searchedTerm, trimmedQuery]);

  const handleClear = () => {
    setPhoneInput('');
    setServerMatches(null);
    setSearchedTerm(null);
    setError(null);
  };

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">CUSTOMER LOOKUP</div>
          <h1>Phone Search</h1>
          <p>
            Search registered businesses and subscriptions by phone number in any format (10-digit local, +91 E.164, or partial digits).
          </p>
        </div>
        <div className="heading-actions">
          <button
            type="button"
            className="button button-secondary"
            onClick={() => {
              businessesQuery.reload();
              subscriptionsQuery.reload();
            }}
          >
            Refresh directory
          </button>
        </div>
      </div>

      <Panel
        title="Search by Phone Number"
        subtitle="Enter a full or partial phone number (for example: 8939889471 or +918939889471)"
      >
        <div style={{ padding: 'var(--space-5)' }}>
          <form onSubmit={(e) => void handleSearch(e)}>
            <div className="form-field">
              <label htmlFor="phone-search-input">Phone Number</label>
              <div style={{ display: 'flex', gap: 'var(--space-3)', flexWrap: 'wrap', alignItems: 'center' }}>
                <input
                  id="phone-search-input"
                  type="tel"
                  style={{ flex: '1 1 280px', height: '40px' }}
                  value={phoneInput}
                  onChange={(e) => {
                    setPhoneInput(e.target.value);
                    setError(null);
                  }}
                  placeholder="8939889471 or +918939889471"
                  disabled={searching}
                />
                <button
                  type="submit"
                  className="button button-primary"
                  style={{ height: '40px' }}
                  disabled={searching}
                >
                  {searching ? 'Searching…' : 'Search'}
                </button>
                {phoneInput ? (
                  <button
                    type="button"
                    className="button button-secondary"
                    style={{ height: '40px' }}
                    onClick={handleClear}
                  >
                    Clear
                  </button>
                ) : null}
              </div>
              <small>
                Matches both 10-digit numbers and country-prefixed E.164 numbers as you type or when submitted.
              </small>
            </div>
          </form>

          {error ? (
            <div className="field-error" role="alert" style={{ marginTop: 'var(--space-3)' }}>
              {error}
            </div>
          ) : null}

          <Notice>
            Lookup combines live normalized matching across registered businesses with server-side HMAC-SHA-256 verification against encrypted phone index records.
          </Notice>
        </div>
      </Panel>

      <div style={{ marginTop: 'var(--space-5)' }}>
        <Panel
          title={trimmedQuery ? `Matching Businesses (${combinedResults.length})` : `Businesses Directory (${combinedResults.length})`}
          subtitle={
            trimmedQuery
              ? `Results matching "${trimmedQuery}"`
              : 'All registered merchant businesses with contact phone & current plan status'
          }
        >
          {businessesQuery.loading && !trimmedQuery ? (
            <LoadingRows count={5} />
          ) : businessesQuery.error ? (
            <ErrorState message={businessesQuery.error} onRetry={businessesQuery.reload} />
          ) : combinedResults.length === 0 ? (
            <EmptyState
              title="No matching businesses found"
              message={`No businesses or subscriptions matched "${trimmedQuery}".`}
            />
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>BUSINESS</th>
                    <th>PHONE</th>
                    <th>BUSINESS STATUS</th>
                    <th>PLAN / SUBSCRIPTION</th>
                    <th>EXPIRES AT</th>
                    <th>ACTIONS</th>
                  </tr>
                </thead>
                <tbody>
                  {combinedResults.map(({ business, subscription }) => {
                    const planTitle = subscription
                      ? subscription.isUnassignedTrial
                        ? 'Free Trial'
                        : subscription.planName || subscription.planId
                      : 'Free Trial';
                    const subStatus = subscription?.status ?? 'TRIAL';

                    return (
                      <tr key={business.id}>
                        <td>
                          <button
                            type="button"
                            className="text-action"
                            style={{ fontWeight: 700, padding: 0, textAlign: 'left' }}
                            onClick={() => navigate(`/businesses/${business.id}`)}
                          >
                            {formatBusinessLabel(business)}
                          </button>
                          <div>
                            <small className="muted">{business.id}</small>
                          </div>
                        </td>
                        <td>
                          <strong>{business.phone || '—'}</strong>
                          {business.ownerEmail ? (
                            <div>
                              <small className="muted">{business.ownerEmail}</small>
                            </div>
                          ) : null}
                        </td>
                        <td>
                          <Badge value={business.status} />
                        </td>
                        <td>
                          <div>
                            <strong>{planTitle}</strong>
                          </div>
                          <div style={{ marginTop: '2px' }}>
                            <Badge value={subStatus} />
                          </div>
                        </td>
                        <td>
                          {subscription?.expiresAt
                            ? formatDate(new Date(subscription.expiresAt).getTime(), reportingTimeZone)
                            : '—'}
                        </td>
                        <td>
                          <button
                            type="button"
                            className="button button-secondary"
                            onClick={() => navigate(`/businesses/${business.id}`)}
                          >
                            Open Details
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </Panel>
      </div>
    </section>
  );
}
