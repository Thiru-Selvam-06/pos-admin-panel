/**
 * Lightweight API helper for direct HTTP calls against the POS Admin API.
 *
 * The Firebase ID token is captured by listening to outgoing page requests
 * (the admin web app attaches `Authorization: Bearer <token>` to every API
 * call). Once captured, `page.request.fetch` is used to call API endpoints
 * directly, which is useful for assertions that are awkward to verify through
 * the UI (idempotency, 403 responses, audit-log IP capture, reversal bounds).
 */

import { Page, APIResponse } from '@playwright/test';

const API_BASE = process.env.API_BASE_URL || 'http://localhost:8787/api/v1';

export class ApiHelper {
  private page: Page;
  private token: string | null = null;
  private captured = false;

  constructor(page: Page) {
    this.page = page;
    // Capture the Bearer token from any outgoing API request.
    this.page.on('request', async (req) => {
      const auth = await req.headerValue('authorization');
      if (auth && auth.startsWith('Bearer ')) {
        this.token = auth.slice('Bearer '.length);
        this.captured = true;
      }
    });
  }

  /** Ensure a token has been captured by triggering a page navigation that calls the API. */
  async ensureToken(): Promise<string> {
    if (this.captured && this.token) return this.token;
    await this.page.goto('/dashboard', { waitUntil: 'domcontentloaded' });
    await this.page.waitForTimeout(1000);
    if (!this.captured || !this.token) {
      throw new Error('Failed to capture Firebase ID token from page requests');
    }
    return this.token;
  }

  private async headers() {
    const token = await this.ensureToken();
    return { Authorization: `Bearer ${token}` };
  }

  async get(path: string, params?: Record<string, string>): Promise<APIResponse> {
    const url = new URL(`${API_BASE}${path}`);
    if (params) Object.entries(params).forEach(([k, v]) => url.searchParams.set(k, v));
    return this.page.request.fetch(url.toString(), {
      method: 'GET',
      headers: await this.headers(),
    });
  }

  async post(path: string, body?: unknown): Promise<APIResponse> {
    return this.page.request.fetch(`${API_BASE}${path}`, {
      method: 'POST',
      headers: { ...(await this.headers()), 'Content-Type': 'application/json' },
      data: body == null ? undefined : JSON.stringify(body),
    });
  }

  async patch(path: string, body?: unknown): Promise<APIResponse> {
    return this.page.request.fetch(`${API_BASE}${path}`, {
      method: 'PATCH',
      headers: { ...(await this.headers()), 'Content-Type': 'application/json' },
      data: body == null ? undefined : JSON.stringify(body),
    });
  }

  async del(path: string, params?: Record<string, string>): Promise<APIResponse> {
    const url = new URL(`${API_BASE}${path}`);
    if (params) Object.entries(params).forEach(([k, v]) => url.searchParams.set(k, v));
    return this.page.request.fetch(url.toString(), {
      method: 'DELETE',
      headers: await this.headers(),
    });
  }
}

export { API_BASE };
