import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

vi.mock('./firebase', () => ({
  auth: {
    currentUser: null,
  },
}));

import {
  ApiHttpError,
  functionsApiClient,
  setUnauthorizedHandler,
} from './functions-api-client';
import { auth } from './firebase';

describe('functionsApiClient', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    vi.restoreAllMocks();
    setUnauthorizedHandler(null);
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
  });

  it('calls public /health without requiring auth', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ status: 'ok', timestamp: '2026-12-04T07:00:00.000Z' }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    );
    globalThis.fetch = fetchMock;

    const result = await functionsApiClient.checkHealth();
    expect(result.status).toBe('ok');
    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [, init] = fetchMock.mock.calls[0];
    expect((init?.headers as Record<string, string>)?.Authorization).toBeUndefined();
  });

  it('sends Bearer ID token and unwraps { success, data } responses', async () => {
    vi.spyOn(auth, 'currentUser', 'get').mockReturnValue({
      getIdToken: vi.fn().mockResolvedValue('test-id-token'),
    } as any);

    const fetchMock = vi.fn().mockResolvedValue(
      new Response(
        JSON.stringify({
          success: true,
          data: {
            items: [{ id: 'biz_1', name: 'Test Store', ownerEmail: 'a@b.com', status: 'ACTIVE' }],
            hasMore: false,
          },
        }),
        { status: 200, headers: { 'Content-Type': 'application/json' } },
      ),
    );
    globalThis.fetch = fetchMock;

    const res = await functionsApiClient.listBusinesses({ limit: 50, status: 'ACTIVE' });
    expect(res.items).toHaveLength(1);
    expect(res.items[0].id).toBe('biz_1');

    const [url, init] = fetchMock.mock.calls[0];
    expect(String(url)).toContain('/businesses?limit=50&status=ACTIVE');
    expect((init?.headers as Record<string, string>)?.Authorization).toBe('Bearer test-id-token');
  });

  it('returns null on 404 for getAccount and searchSubscriptionByPhone', async () => {
    vi.spyOn(auth, 'currentUser', 'get').mockReturnValue({
      getIdToken: vi.fn().mockResolvedValue('test-id-token'),
    } as any);

    globalThis.fetch = vi.fn().mockImplementation(() =>
      Promise.resolve(
        new Response(JSON.stringify({ success: false, error: 'Not found' }), {
          status: 404,
          headers: { 'Content-Type': 'application/json' },
        }),
      ),
    );

    expect(await functionsApiClient.getAccount('biz_missing')).toBeNull();
    expect(await functionsApiClient.searchSubscriptionByPhone('+918072167070')).toBeNull();
  });

  it('invokes unauthorized handler on 401 and throws ApiHttpError on 403/500', async () => {
    vi.spyOn(auth, 'currentUser', 'get').mockReturnValue({
      getIdToken: vi.fn().mockResolvedValue('test-id-token'),
    } as any);

    const onUnauthorized = vi.fn();
    setUnauthorizedHandler(onUnauthorized);

    globalThis.fetch = vi.fn().mockResolvedValueOnce(
      new Response(JSON.stringify({ success: false, error: 'Expired' }), { status: 401 }),
    );
    await expect(functionsApiClient.getMe()).rejects.toBeInstanceOf(ApiHttpError);
    expect(onUnauthorized).toHaveBeenCalledTimes(1);

    globalThis.fetch = vi.fn().mockResolvedValueOnce(
      new Response(JSON.stringify({ success: false, error: 'Missing capability' }), { status: 403 }),
    );
    await expect(functionsApiClient.getMe()).rejects.toMatchObject({
      status: 403,
      message: 'Permission denied: Missing capability',
    });

    globalThis.fetch = vi.fn().mockResolvedValueOnce(
      new Response(JSON.stringify({ success: false, error: 'Database down' }), { status: 500 }),
    );
    await expect(functionsApiClient.getMe()).rejects.toMatchObject({
      status: 500,
      message: 'Server error: Database down',
    });
  });

  it('calls correct account, subscription, and payment endpoints', async () => {
    vi.spyOn(auth, 'currentUser', 'get').mockReturnValue({
      getIdToken: vi.fn().mockResolvedValue('test-id-token'),
    } as any);

    const fetchMock = vi.fn().mockImplementation(() =>
      Promise.resolve(
        new Response(JSON.stringify({ success: true, data: { id: 'ok' } }), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      ),
    );
    globalThis.fetch = fetchMock;

    await functionsApiClient.updateAccount('biz_1', { email: 'new@example.com' });
    expect(String(fetchMock.mock.calls[0][0])).toContain('/businesses/biz_1/account');
    expect(fetchMock.mock.calls[0][1]?.method).toBe('PATCH');

    await functionsApiClient.disableAccount('biz_1');
    expect(String(fetchMock.mock.calls[1][0])).toContain('/businesses/biz_1/account/disable');
    expect(fetchMock.mock.calls[1][1]?.method).toBe('POST');

    await functionsApiClient.assignSubscription({
      businessId: 'biz_1',
      planId: 'MONTHLY',
      planVersion: 1,
      expiresAt: '2027-01-01T00:00:00.000Z',
    });
    expect(String(fetchMock.mock.calls[2][0])).toMatch(/\/subscriptions$/);
    expect(fetchMock.mock.calls[2][1]?.method).toBe('POST');

    await functionsApiClient.reversePayment('pay_1', { reason: 'Duplicate charge' });
    expect(String(fetchMock.mock.calls[3][0])).toContain('/payments/pay_1/reverse');
    expect(fetchMock.mock.calls[3][1]?.method).toBe('POST');

    await functionsApiClient.listAdmins();
    expect(String(fetchMock.mock.calls[4][0])).toMatch(/\/admins$/);
    expect(fetchMock.mock.calls[4][1]?.method).toBe('GET');

    await functionsApiClient.issueTicket('biz_1');
    expect(String(fetchMock.mock.calls[5][0])).toMatch(/\/pos\/ticket$/);
    expect(fetchMock.mock.calls[5][1]?.method).toBe('POST');

    await functionsApiClient.deleteAuditLogs('2026-01-01T00:00:00.000Z', 50);
    expect(String(fetchMock.mock.calls[6][0])).toMatch(/\/audit$/);
    expect(fetchMock.mock.calls[6][1]?.method).toBe('DELETE');

    await functionsApiClient.getStats();
    expect(String(fetchMock.mock.calls[7][0])).toMatch(/\/stats$/);
  });
});
