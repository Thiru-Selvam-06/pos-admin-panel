/**
 * @pos-admin/shared
 * 
 * Shared types, functions, and constants for POS Admin Panel
 * Generated from /contract
 */

// Types
export * from './types';

// State computation
export * from './state';

// Capabilities
export * from './capabilities';

// Constants
export * from './constants';

// Re-export for convenience
export { computeSubscriptionState, computeEffectiveBusinessLimit } from './state';
export { hasCapability, hasAllCapabilities, hasAnyCapability, CAPABILITIES, ROLE_CAPABILITIES } from './capabilities';
export { CONFIG, FIRESTORE_LIMITS, WORKER_LIMITS, FIRESTORE_FREE_LIMITS, SENSITIVE_ACTIONS } from './constants';
