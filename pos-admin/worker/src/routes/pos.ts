import { Hono } from 'hono';
import { authMiddleware } from '../middleware/auth';
import { requireCapability } from '../middleware/capabilities';
import { logAudit } from '../middleware/audit';
import { 
  getSubscription, getBusiness, getPlan, createTicket, getTicket, deleteTicket
} from '../services/firestore';
import { AuthVariables } from '../middleware/auth';
import { CAPABILITIES } from '../middleware/capabilities';
import { signTicket } from '../services/tickets';
import { Timestamp } from 'firebase-admin/firestore';
import { computeSubscriptionStatus } from '../services/subscriptions';

const pos = new Hono<{ Variables: AuthVariables }>();

// POST /api/v1/pos/ticket - Generate signed ticket for POS app
// This is called by the POS app (or a Worker scheduled job) to get a fresh ticket
pos.post('/ticket', authMiddleware, async (c) => {
  const body = await c.req.json();
  const { businessId, hours = 72 } = body;
  
  if (!businessId) {
    return c.json({ error: 'businessId is required' }, 400);
  }
  
  // Validate hours (max 72)
  const ticketHours = Math.min(Math.max(1, hours), 72);
  
  // Get subscription
  const sub = await getSubscription(businessId);
  if (!sub) {
    return c.json({ error: 'Subscription not found' }, 404);
  }
  
  // Check subscription status
  const status = computeSubscriptionStatus(sub);
  if (status === 'frozen') {
    return c.json({ error: 'Subscription is frozen' }, 403);
  }
  
  // Get business
  const business = await getBusiness(businessId);
  if (!business) {
    return c.json({ error: 'Business not found' }, 404);
  }
  
  // Get plan features
  const plan = await getPlan(sub.planId);
  const planVersion = plan?.versions.find(v => v.version === sub.planVersion);
  
  const now = Timestamp.now();
  const expiresAt = Timestamp.fromMillis(now.toMillis() + ticketHours * 60 * 60 * 1000);
  
  // Check for existing valid ticket
  const existingTicket = await getTicket(businessId);
  if (existingTicket && existingTicket.expiresAt.toMillis() > now.toMillis()) {
    // Return existing ticket if still valid
    return c.json({ 
      data: {
        ticket: existingTicket.signature,
        expiresAt: existingTicket.expiresAt.toMillis()
      }
    });
  }
  
  // Create new ticket
  const ticket = await signTicket({
    businessId,
    subscriptionId: sub.id,
    planId: sub.planId,
    planVersion: sub.planVersion,
    features: planVersion?.features || [],
    expiresAt,
    issuedBy: 'pos-admin-worker'
  });
  
  // Store ticket
  await createTicket(ticket);
  
  await logAudit(c, 'pos.ticket.issue', 'ticket', businessId, undefined, { expiresAt: expiresAt.toMillis() });
  
  return c.json({ 
    data: {
      ticket: ticket.signature,
      expiresAt: expiresAt.toMillis()
    }
  });
});

// GET /api/v1/pos/ticket/:businessId - Get current ticket
pos.get('/ticket/:businessId', authMiddleware, async (c) => {
  const businessId = c.req.param('businessId');
  if (!businessId) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  
  const ticket = await getTicket(businessId);
  if (!ticket) {
    return c.json({ error: 'No ticket found' }, 404);
  }
  
  const now = Timestamp.now();
  if (ticket.expiresAt.toMillis() <= now.toMillis()) {
    // Ticket expired, delete it
    await deleteTicket(businessId);
    return c.json({ error: 'Ticket expired' }, 404);
  }
  
  return c.json({ 
    data: {
      ticket: ticket.signature,
      expiresAt: ticket.expiresAt.toMillis(),
      features: ticket.features,
      planId: ticket.planId,
      planVersion: ticket.planVersion
    }
  });
});

// DELETE /api/v1/pos/ticket/:businessId - Revoke ticket
pos.delete('/ticket/:businessId', authMiddleware, requireCapability(CAPABILITIES.SUB_SUSPEND), async (c) => {
  const businessId = c.req.param('businessId');
  if (!businessId) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  
  await deleteTicket(businessId);
  
  await logAudit(c, 'pos.ticket.revoke', 'ticket', businessId);
  
  return c.json({ success: true });
});

export default pos;