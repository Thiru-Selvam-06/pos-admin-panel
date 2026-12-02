/**
 * Admin API Layer - Spark Plan Compatible
 * 
 * ARCHITECTURE:
 * - Read operations → Firestore Client SDK (firestore-read.ts)
 * - Write operations → Firestore Client SDK (firestore-api.ts) WITH Security Rules
 * 
 * SECURITY:
 * - All operations enforce admin custom claim via Security Rules
 * - Phone hashing: NOT AVAILABLE (requires Cloud Functions)
 * - Audit logs: Client-written (not cryptographically secure)
 * - Payment validation: UI-level only (not server-enforced)
 * 
 * LIMITATIONS (Spark Plan):
 * - No phone-based subscription lookup (use subscription ID instead)
 * - No mobile subscription claiming (requires Cloud Functions)
 * - Audit logs are convenience only, not compliance-grade
 */

import * as firestoreRead from './firestore-read';
import * as firestoreApi from './firestore-api';

/** 
 * Admin operations - all implemented via Firestore SDK
 */
export type AdminCallable =
  // Read operations (Firestore Client SDK)
  | 'getAdminDashboard'
  | 'listAdminData'
  // Write operations (Firestore Client SDK + Security Rules)
  | 'createSubscription'
  | 'manageSubscription'
  | 'recordSubscriptionPayment'
  | 'correctSubscriptionPayment';

/** 
 * Unified admin call interface
 * Routes operations to appropriate Firestore SDK functions
 */
export async function callAdmin<TPayload extends object, TResult = unknown>(
  name: AdminCallable,
  payload: TPayload,
): Promise<TResult> {
  try {
    switch (name) {
      // ====================================================================
      // READ OPERATIONS - Firestore Client SDK (firestore-read.ts)
      // ====================================================================
      case 'getAdminDashboard': {
        const { timeZone } = payload as { timeZone: string };
        return await firestoreRead.getAdminDashboard(timeZone) as TResult;
      }

      case 'listAdminData': {
        const { kind, limit, filters } = payload as { 
          kind: 'businesses' | 'subscriptions' | 'payments' | 'activity';
          limit?: number;
          filters?: Record<string, unknown>;
        };
        return await firestoreRead.listAdminData(kind, limit, filters) as TResult;
      }

      // ====================================================================
      // WRITE OPERATIONS - Firestore Client SDK (firestore-api.ts)
      // ====================================================================
      case 'createSubscription': {
        return await firestoreApi.createSubscription(payload as firestoreApi.CreateSubscriptionPayload) as TResult;
      }

      case 'manageSubscription': {
        await firestoreApi.manageSubscription(payload as firestoreApi.ManageSubscriptionPayload);
        return {} as TResult;
      }

      case 'recordSubscriptionPayment': {
        const paymentId = await firestoreApi.recordSubscriptionPayment(payload as firestoreApi.RecordPaymentPayload);
        return { paymentId } as TResult;
      }

      case 'correctSubscriptionPayment': {
        const correctionId = await firestoreApi.correctSubscriptionPayment(payload as firestoreApi.CorrectPaymentPayload);
        return { correctionId } as TResult;
      }

      default:
        throw new Error(`Unknown admin operation: ${name}`);
    }
  } catch (error) {
    // Re-throw with better error message
    if (error instanceof Error) {
      throw error;
    }
    throw new Error('Admin operation failed');
  }
}

// Export read operations for direct use if needed
export { getAdminDashboard, listAdminData, searchSubscriptionsByPhone } from './firestore-read';
