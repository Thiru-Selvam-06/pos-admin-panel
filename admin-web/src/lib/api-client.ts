/**
 * API Client for POS Admin Panel
 * Connects to Cloudflare Worker API (replaces direct Firestore access)
 */

import { auth } from './firebase';
import type {
  Admin,
  Business,
  Subscription,
  Plan,
  Payment,
  Stats,
  AuditLog,
  Ticket,
  ApiError,
} from '@pos-admin/shared';

export class ApiClient {
  private baseUrl: string;

  constructor() {
    // In development, API runs on localhost:8787
    // In production, same origin (served by Worker)
    this.baseUrl = import.meta.env.DEV
      ? 'http://localhost:8787/api/v1'
      : '/api/v1';
  }

  // ==================== Session ====================

  async getMe(): Promise<Admin> {
    return this.request<Admin>('GET', '/me');
  }

  // ==================== Admins ====================

  async listAdmins(params?: { pageSize?: number; cursor?: string }): Promise<{ admins: Admin[]; nextCursor?: string }> {
    const query = new URLSearchParams();
    if (params?.pageSize) query.set('pageSize', params.pageSize.toString());
    if (params?.cursor) query.set('cursor', params.cursor);
    
    return this.request<{ admins: Admin[]; nextCursor?: string }>(
      'GET',
      `/admins${query.toString() ? `?${query}` : ''}`
    );
  }

  async createAdmin(data: {
    uid: string;
    email: string;
    role: string;
    capabilities: string[];
  }): Promise<Admin> {
    return this.request<Admin>('POST', '/admins', data);
  }

  async updateAdmin(uid: string, data: {
    version: number;
    role?: string;
    capabilities?: string[];
    status?: 'ACTIVE' | 'DISABLED';
  }): Promise<Admin> {
    return this.request<Admin>('PATCH', `/admins/${uid}`, data);
  }

  async deleteAdmin(uid: string): Promise<void> {
    return this.request<void>('DELETE', `/admins/${uid}`);
  }

  // ==================== Businesses ====================

  async listBusinesses(params?: {
    pageSize?: number;
    cursor?: string;
    status?: 'ACTIVE' | 'SUSPENDED';
  }): Promise<{ businesses: Business[]; nextCursor?: string }> {
    const query = new URLSearchParams();
    if (params?.pageSize) query.set('pageSize', params.pageSize.toString());
    if (params?.cursor) query.set('cursor', params.cursor);
    if (params?.status) query.set('status', params.status);
    
    return this.request<{ businesses: Business[]; nextCursor?: string }>(
      'GET',
      `/businesses${query.toString() ? `?${query}` : ''}`
    );
  }

  async getBusiness(id: string): Promise<Business> {
    return this.request<Business>('GET', `/businesses/${id}`);
  }

  async createBusiness(data: {
    businessId: string;
    accountId: string;
    name: string;
    ownerUid: string;
    ownerEmail: string;
  }): Promise<Business> {
    return this.request<Business>('POST', '/businesses', data);
  }

  async updateBusiness(id: string, data: {
    version: number;
    name?: string;
    memberUids?: string[];
    status?: 'ACTIVE' | 'SUSPENDED';
  }): Promise<Business> {
    return this.request<Business>('PATCH', `/businesses/${id}`, data);
  }

  async transferBusiness(id: string, data: {
    newAccountId: string;
    newOwnerUid: string;
    reason: string;
  }): Promise<Business> {
    return this.request<Business>('POST', `/businesses/${id}/transfer`, data);
  }

  // ==================== Subscriptions ====================

  async getSubscription(businessId: string): Promise<Subscription> {
    return this.request<Subscription>('GET', `/subscriptions/${businessId}`);
  }

  async assignPlan(businessId: string, data: {
    planId: string;
    planVersion: number;
  }): Promise<Subscription> {
    return this.request<Subscription>('POST', `/subscriptions/${businessId}/assign`, data);
  }

  async suspendSubscription(businessId: string, reason: string): Promise<Subscription> {
    return this.request<Subscription>('POST', `/subscriptions/${businessId}/suspend`, { reason });
  }

  async resumeSubscription(businessId: string): Promise<Subscription> {
    return this.request<Subscription>('POST', `/subscriptions/${businessId}/resume`);
  }

  // ==================== Plans ====================

  async listPlans(): Promise<{ plans: Plan[] }> {
    return this.request<{ plans: Plan[] }>('GET', '/plans');
  }

  async createPlan(data: {
    planId: string;
    name: string;
    description: string;
    version: {
      version: number;
      capabilities: Record<string, any>;
      limits: {
        businessLimit: number;
        deviceLimit: number;
        userLimit: number;
      };
      priceDisplay: string;
    };
  }): Promise<Plan> {
    return this.request<Plan>('POST', '/plans', data);
  }

  async createPlanVersion(planId: string, data: {
    version: number;
    capabilities: Record<string, any>;
    limits: {
      businessLimit: number;
      deviceLimit: number;
      userLimit: number;
    };
    priceDisplay: string;
  }): Promise<any> {
    return this.request<any>('POST', `/plans/${planId}/versions`, data);
  }

  // ==================== Payments ====================

  async listPayments(params?: {
    businessId?: string;
    pageSize?: number;
    cursor?: string;
  }): Promise<{ payments: Payment[]; nextCursor?: string }> {
    const query = new URLSearchParams();
    if (params?.businessId) query.set('businessId', params.businessId);
    if (params?.pageSize) query.set('pageSize', params.pageSize.toString());
    if (params?.cursor) query.set('cursor', params.cursor);
    
    return this.request<{ payments: Payment[]; nextCursor?: string }>(
      'GET',
      `/payments${query.toString() ? `?${query}` : ''}`
    );
  }

  async recordPayment(data: {
    paymentId: string;
    businessId: string;
    amount: number;
    currency: string;
    days: number;
    method: string;
    reference?: string;
  }): Promise<Payment> {
    return this.request<Payment>('POST', '/payments', data);
  }

  async reversePayment(paymentId: string, reason: string): Promise<Payment> {
    return this.request<Payment>('POST', `/payments/${paymentId}/reverse`, { reason });
  }

  // ==================== Stats ====================

  async getStats(): Promise<Stats> {
    return this.request<Stats>('GET', '/stats');
  }

  // ==================== Audit ====================

  async listAuditLogs(params?: {
    pageSize?: number;
    cursor?: string;
    action?: string;
    actor?: string;
  }): Promise<{ logs: AuditLog[]; nextCursor?: string }> {
    const query = new URLSearchParams();
    if (params?.pageSize) query.set('pageSize', params.pageSize.toString());
    if (params?.cursor) query.set('cursor', params.cursor);
    if (params?.action) query.set('action', params.action);
    if (params?.actor) query.set('actor', params.actor);
    
    return this.request<{ logs: AuditLog[]; nextCursor?: string }>(
      'GET',
      `/audit${query.toString() ? `?${query}` : ''}`
    );
  }

  async deleteAuditLogs(before: string, limit: number): Promise<{ deleted: number; hasMore: boolean }> {
    const query = new URLSearchParams();
    query.set('before', before);
    query.set('limit', limit.toString());
    
    return this.request<{ deleted: number; hasMore: boolean }>(
      'DELETE',
      `/audit?${query}`
    );
  }

  // ==================== POS Ticket ====================

  async issueTicket(businessId: string): Promise<Ticket> {
    return this.request<Ticket>('POST', '/pos/ticket', { businessId });
  }

  // ==================== Helper Methods ====================

  private async request<T>(
    method: string,
    path: string,
    body?: any
  ): Promise<T> {
    const token = await this.getIdToken();

    const response = await fetch(`${this.baseUrl}${path}`, {
      method,
      headers: {
        'Authorization': `Bearer ${token}`,
        'Content-Type': 'application/json',
      },
      body: body ? JSON.stringify(body) : undefined,
    });

    if (!response.ok) {
      const error: ApiError = await response.json();
      throw new ApiClientError(
        error.error.code,
        error.error.message,
        response.status,
        error.error.details
      );
    }

    // Handle 204 No Content
    if (response.status === 204) {
      return undefined as T;
    }

    return response.json();
  }

  private async getIdToken(): Promise<string> {
    const user = auth.currentUser;
    if (!user) {
      throw new Error('Not authenticated');
    }

    // Force refresh if token is older than 50 minutes
    const tokenResult = await user.getIdTokenResult();
    const ageMinutes = (Date.now() - new Date(tokenResult.authTime).getTime()) / 1000 / 60;
    
    return user.getIdToken(ageMinutes > 50);
  }
}

export class ApiClientError extends Error {
  constructor(
    public code: string,
    message: string,
    public statusCode: number,
    public details?: Record<string, unknown>
  ) {
    super(message);
    this.name = 'ApiClientError';
  }

  isAuthError(): boolean {
    return this.code === 'UNAUTHENTICATED' || this.code === 'FORBIDDEN';
  }

  isReauthRequired(): boolean {
    return this.code === 'REAUTH_REQUIRED';
  }

  isNotFound(): boolean {
    return this.code === 'NOT_FOUND';
  }

  isConflict(): boolean {
    return this.code === 'CONFLICT';
  }

  isValidationError(): boolean {
    return this.code === 'VALIDATION';
  }
}

// Singleton instance
export const apiClient = new ApiClient();
