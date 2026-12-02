/**
 * System constants from /contract/capabilities.json
 */

export const CONFIG = {
  BASE_CURRENCY: 'INR',
  EXPIRING_DAYS: 7,
  TRIAL_DAYS: 7,
  MAX_OFFLINE_HOURS: 72,
  MAX_MEMBERS: 20,
  MAX_PAGE_SIZE: 25,
  REAUTH_WINDOW_MINUTES: 5,
  ADMIN_CACHE_SECONDS: 60,
  PLAN_CACHE_SECONDS: 300,
  TICKET_VERSION: 1,
} as const;

export const FIRESTORE_LIMITS = {
  MAX_BATCH_SIZE: 500,
  MAX_TRANSACTION_SIZE: 500,
  MAX_DOCUMENT_SIZE_MB: 1,
  MAX_INDEX_ENTRIES: 40000,
} as const;

export const WORKER_LIMITS = {
  FREE_CPU_MS: 10,
  FREE_REQUESTS_PER_DAY: 100000,
  FREE_SUBREQUESTS: 50,
} as const;

export const FIRESTORE_FREE_LIMITS = {
  READS_PER_DAY: 50000,
  WRITES_PER_DAY: 20000,
  DELETES_PER_DAY: 20000,
  STORAGE_GB: 1,
} as const;

/**
 * Actions that require recent authentication
 */
export const SENSITIVE_ACTIONS = [
  'admin.manage',
  'business.transfer',
  'audit.delete',
  'plan.rollout',
] as const;

/**
 * Maximum retry attempts for idempotent operations
 */
export const MAX_RETRIES = 3;

/**
 * Default pagination cursor format
 */
export type Cursor = string;

/**
 * Timestamp format (ISO 8601)
 */
export type Timestamp = string;

/**
 * UUID format for IDs
 */
export type UUID = string;
