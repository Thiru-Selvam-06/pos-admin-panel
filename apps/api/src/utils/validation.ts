/**
 * Validation Utilities
 * Common validation helpers using Zod
 */

import { z } from 'zod';

/**
 * Pagination query parameters
 */
export const cursorPaginationSchema = z.object({
  pageSize: z.coerce.number().int().min(1).max(25).default(25),
  cursor: z.string().optional(),
});

/**
 * Common ID parameter
 */
export const idParamSchema = z.object({
  id: z.string().min(1),
});

/**
 * Date range query parameters
 */
export const dateRangeSchema = z.object({
  startDate: z.string().datetime().optional(),
  endDate: z.string().datetime().optional(),
});

/**
 * Validate and parse request body
 */
export async function validateBody<T extends z.ZodTypeAny>(
  schema: T,
  body: unknown
): Promise<z.infer<T>> {
  return schema.parseAsync(body);
}

/**
 * Validate and parse query parameters
 */
export function validateQuery<T extends z.ZodTypeAny>(
  schema: T,
  query: Record<string, string | string[]>
): z.infer<T> {
  return schema.parse(query);
}

/**
 * Validate and parse path parameters
 */
export function validateParams<T extends z.ZodTypeAny>(
  schema: T,
  params: Record<string, string>
): z.infer<T> {
  return schema.parse(params);
}

/**
 * Admin creation schema
 */
export const createAdminSchema = z.object({
  uid: z.string().min(1),
  email: z.string().email(),
  role: z.enum(['SUPER_ADMIN', 'SUB_ADMIN', 'WORKER']),
  capabilities: z.array(z.string()),
});

/**
 * Admin update schema
 * Must include at least one field to update (besides version)
 */
export const updateAdminSchema = z.object({
  version: z.number().int(),
  role: z.enum(['SUPER_ADMIN', 'SUB_ADMIN', 'WORKER']).optional(),
  capabilities: z.array(z.string()).optional(),
  status: z.enum(['ACTIVE', 'DISABLED']).optional(),
}).refine(
  (data) => data.role !== undefined || data.capabilities !== undefined || data.status !== undefined,
  { message: 'At least one field (role, capabilities, or status) must be provided' }
);

/**
 * Business creation schema
 */
export const createBusinessSchema = z.object({
  businessId: z.string().min(1),
  accountId: z.string().min(1),
  name: z.string().min(1),
  ownerUid: z.string().min(1),
  ownerEmail: z.string().email(),
});

/**
 * Business update schema
 */
export const updateBusinessSchema = z.object({
  version: z.number().int(),
  name: z.string().min(1).optional(),
  memberUids: z.array(z.string()).max(20).optional(),
  status: z.enum(['ACTIVE', 'SUSPENDED']).optional(),
});

/**
 * Business transfer schema
 */
export const transferBusinessSchema = z.object({
  newAccountId: z.string().min(1),
  newOwnerUid: z.string().min(1),
  reason: z.string().min(1),
});

/**
 * Assign plan schema
 */
export const assignPlanSchema = z.object({
  planId: z.string().min(1),
  planVersion: z.number().int().min(1),
});

/**
 * Suspend subscription schema
 */
export const suspendSubscriptionSchema = z.object({
  reason: z.string().min(1),
});

/**
 * Create plan schema
 */
export const createPlanSchema = z.object({
  planId: z.string().min(1),
  name: z.string().min(1),
  description: z.string(),
  version: z.object({
    version: z.number().int().min(1),
    capabilities: z.record(z.union([z.boolean(), z.number(), z.string()])),
    limits: z.object({
      businessLimit: z.number().int().min(1),
      deviceLimit: z.number().int().min(1),
      userLimit: z.number().int().min(1),
    }),
    priceDisplay: z.string(),
  }),
});

/**
 * Create plan version schema
 */
export const createPlanVersionSchema = z.object({
  version: z.number().int().min(1),
  capabilities: z.record(z.union([z.boolean(), z.number(), z.string()])),
  limits: z.object({
    businessLimit: z.number().int().min(1),
    deviceLimit: z.number().int().min(1),
    userLimit: z.number().int().min(1),
  }),
  priceDisplay: z.string(),
});

/**
 * Record payment schema
 */
export const recordPaymentSchema = z.object({
  paymentId: z.string().min(1),
  businessId: z.string().min(1),
  amount: z.number().positive(),
  currency: z.string().regex(/^[A-Z]{3}$/),
  days: z.number().int().min(1),
  method: z.string().min(1),
  reference: z.string().optional(),
});

/**
 * Reverse payment schema
 */
export const reversePaymentSchema = z.object({
  reason: z.string().min(1),
});

/**
 * Issue ticket schema
 */
export const issueTicketSchema = z.object({
  businessId: z.string().min(1),
});

/**
 * Business list query schema
 */
export const businessListQuerySchema = cursorPaginationSchema.extend({
  status: z.enum(['ACTIVE', 'SUSPENDED']).optional(),
});

/**
 * Payment list query schema
 */
export const paymentListQuerySchema = cursorPaginationSchema.extend({
  businessId: z.string().optional(),
});

/**
 * Audit log query schema
 */
export const auditLogQuerySchema = cursorPaginationSchema.extend({
  action: z.string().optional(),
  actor: z.string().optional(),
});

/**
 * Delete audit logs schema
 */
export const auditDeleteQuerySchema = z.object({
  before: z.string().datetime(),
  limit: z.coerce.number().int().min(1).max(500),
});

/**
 * Admin response schema
 */
export const adminResponseSchema = z.object({
  uid: z.string().min(1),
  email: z.string().email(),
  role: z.enum(['SUPER_ADMIN', 'SUB_ADMIN', 'WORKER']),
  capabilities: z.array(z.string()),
  status: z.enum(['ACTIVE', 'DISABLED']),
  createdAt: z.string().datetime(),
  version: z.number().int(),
});

/**
 * Business response schema
 */
export const businessResponseSchema = z.object({
  businessId: z.string().min(1),
  accountId: z.string().min(1),
  name: z.string().min(1),
  ownerUid: z.string().min(1),
  ownerEmail: z.string().email(),
  memberUids: z.array(z.string()),
  status: z.enum(['ACTIVE', 'SUSPENDED']),
  trialUsed: z.boolean(),
  version: z.number().int(),
  createdAt: z.string().datetime(),
});

/**
 * Subscription response schema
 */
export const subscriptionResponseSchema = z.object({
  businessId: z.string().min(1),
  planId: z.string().min(1),
  planVersion: z.number().int().min(1),
  trialEndsAt: z.string().datetime().nullable(),
  paidUntil: z.string().datetime().nullable(),
  adminOverride: z.enum(['SUSPENDED']).nullable(),
  state: z.enum(['TRIAL', 'PAID', 'EXPIRING', 'FROZEN']),
  stateComputedAt: z.string().datetime(),
});

/**
 * Ticket response schema
 */
export const ticketResponseSchema = z.object({
  v: z.number().int().min(1),
  kid: z.string().min(1),
  bid: z.string().min(1),
  planId: z.string().min(1),
  planVersion: z.number().int().min(1),
  state: z.string(),
  capabilities: z.record(z.union([z.boolean(), z.number(), z.string()])),
  limits: z.record(z.union([z.boolean(), z.number(), z.string()])),
  issuedAt: z.string().datetime(),
  validUntil: z.string().datetime(),
  mustSyncBefore: z.string().datetime(),
  freezeAt: z.string().datetime().nullable(),
  nonce: z.string().min(1),
  signature: z.string().min(1),
});

// PascalCase aliases for backward compatibility with tests
export const CreateAdminSchema = createAdminSchema;
export const UpdateAdminSchema = updateAdminSchema;
export const CreateBusinessSchema = createBusinessSchema;
export const UpdateBusinessSchema = updateBusinessSchema;
export const TransferBusinessSchema = transferBusinessSchema;
export const AssignPlanSchema = assignPlanSchema;
export const SuspendSubscriptionSchema = suspendSubscriptionSchema;
export const CreatePlanSchema = createPlanSchema;
export const CreatePlanVersionSchema = createPlanVersionSchema;
export const RecordPaymentSchema = recordPaymentSchema;
export const ReversePaymentSchema = reversePaymentSchema;
export const IssueTicketSchema = issueTicketSchema;
export { cursorPaginationSchema as PaginationQuerySchema };
export const BusinessListQuerySchema = businessListQuerySchema;
export const PaymentListQuerySchema = paymentListQuerySchema;
export const AuditLogQuerySchema = auditLogQuerySchema;
export const AuditDeleteQuerySchema = auditDeleteQuerySchema;
export const AdminResponseSchema = adminResponseSchema;
export const BusinessResponseSchema = businessResponseSchema;
export const SubscriptionResponseSchema = subscriptionResponseSchema;
export const TicketResponseSchema = ticketResponseSchema;