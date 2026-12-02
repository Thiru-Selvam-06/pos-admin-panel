import { z } from 'zod';

// ============================================================================
// Admin Schemas
// ============================================================================

export const createAdminSchema = z.object({
  email: z.string().email(),
  displayName: z.string().min(1).max(100),
  role: z.enum(['super', 'sub', 'worker']),
  capabilities: z.array(z.string()).optional()
});

export const updateAdminSchema = z.object({
  displayName: z.string().min(1).max(100).optional(),
  role: z.enum(['super', 'sub', 'worker']).optional(),
  capabilities: z.array(z.string()).optional(),
  status: z.enum(['active', 'disabled']).optional()
});

// ============================================================================
// Business Schemas
// ============================================================================

export const createBusinessSchema = z.object({
  name: z.string().min(1).max(200),
  ownerEmail: z.string().email(),
  accountId: z.string().optional() // Will be created if not provided
});

export const updateBusinessSchema = z.object({
  name: z.string().min(1).max(200).optional(),
  ownerEmail: z.string().email().optional(),
  status: z.enum(['active', 'suspended', 'transferred']).optional()
});

export const transferBusinessSchema = z.object({
  newOwnerEmail: z.string().email()
});

// ============================================================================
// Account Schemas
// ============================================================================

export const createAccountSchema = z.object({
  businessId: z.string(),
  email: z.string().email(),
  password: z.string().min(8).max(128) // Firebase will handle hashing
});

export const updateAccountSchema = z.object({
  email: z.string().email().optional(),
  status: z.enum(['pending', 'active', 'disabled']).optional()
});

// ============================================================================
// Plan Schemas
// ============================================================================

export const planVersionSchema = z.object({
  version: z.number().int().positive(),
  priceMinor: z.number().int().nonnegative(),
  billingCycleDays: z.number().int().positive(),
  features: z.array(z.string()),
  effectiveFrom: z.string().datetime(), // ISO 8601
  deprecatedAt: z.string().datetime().optional()
});

export const createPlanSchema = z.object({
  id: z.string().min(1).max(50).regex(/^[a-z0-9-]+$/),
  name: z.string().min(1).max(100),
  description: z.string().max(500).optional(),
  currency: z.string().length(3).default('INR'),
  versions: z.array(planVersionSchema).min(1)
});

export const addPlanVersionSchema = planVersionSchema;

export const updatePlanVersionSchema = z.object({
  version: z.number().int().positive(),
  priceMinor: z.number().int().nonnegative().optional(),
  billingCycleDays: z.number().int().positive().optional(),
  features: z.array(z.string()).optional(),
  deprecatedAt: z.string().datetime().optional().nullable()
});

// ============================================================================
// Subscription Schemas
// ============================================================================

export const assignSubscriptionSchema = z.object({
  businessId: z.string(),
  planId: z.string(),
  planVersion: z.number().int().positive(),
  startsAt: z.string().datetime().optional(), // Defaults to now
  trialDays: z.number().int().nonnegative().optional() // 0 = no trial
});

export const suspendSubscriptionSchema = z.object({
  businessId: z.string(),
  reason: z.string().max(500).optional()
});

export const resumeSubscriptionSchema = z.object({
  businessId: z.string()
});

export const renewSubscriptionSchema = z.object({
  businessId: z.string(),
  billingCycleDays: z.number().int().positive() // Override plan default
});

// ============================================================================
// Payment Schemas
// ============================================================================

export const recordPaymentSchema = z.object({
  businessId: z.string(),
  amountMinor: z.number().int().positive(),
  currency: z.string().length(3).default('INR'),
  paidAt: z.string().datetime().optional(), // Defaults to now
  note: z.string().max(500).optional()
});

export const reversePaymentSchema = z.object({
  paymentId: z.string(),
  reason: z.string().max(500).optional()
});

// ============================================================================
// Query Schemas
// ============================================================================

export const paginationSchema = z.object({
  limit: z.coerce.number().int().positive().max(100).default(20),
  offset: z.coerce.number().int().nonnegative().default(0)
});

export const businessListQuerySchema = paginationSchema.extend({
  status: z.enum(['active', 'suspended', 'transferred']).optional()
});

export const subscriptionListQuerySchema = paginationSchema.extend({
  status: z.enum(['trial', 'paid', 'expiring', 'frozen']).optional()
});

export const paymentListQuerySchema = paginationSchema.extend({
  businessId: z.string().optional()
});

export const auditListQuerySchema = paginationSchema.extend({
  adminUid: z.string().optional(),
  resourceType: z.enum(['admin', 'business', 'account', 'plan', 'subscription', 'payment']).optional(),
  resourceId: z.string().optional(),
  action: z.string().optional()
});

// ============================================================================
// Validation Helper
// ============================================================================

export function validate<T>(schema: z.ZodSchema<T>, data: unknown): T {
  const result = schema.safeParse(data);
  if (!result.success) {
    const errors = result.error.errors.map(e => `${e.path.join('.')}: ${e.message}`).join('; ');
    throw new Error(`Validation failed: ${errors}`);
  }
  return result.data;
}