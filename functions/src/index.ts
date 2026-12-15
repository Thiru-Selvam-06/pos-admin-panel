import * as functions from 'firebase-functions';
import { defineSecret } from 'firebase-functions/params';
import express from 'express';
import cors from 'cors';
import { authenticate } from './middleware/auth';
import { authenticatePosUser } from './middleware/pos-user-auth';
import { rateLimit } from './middleware/rate-limit';
import { db } from './lib/firebase-admin';
import { computeStatus } from './lib/subscription-service';
import { getCachedStats, setCachedStats } from './lib/stats-cache';
import { getPublicTicketJwks } from './lib/ticket-service';
import { dispatchDuePushJobs, dispatchPushJob, PUSH_JOBS } from './lib/broadcast-push-service';
import usersRouter from './routes/users';
import businessesRouter from './routes/businesses';
import accountsRouter from './routes/accounts';
import clientRouter from './routes/client';
import subscriptionsRouter from './routes/subscriptions';
import paymentsRouter from './routes/payments';
import phoneSearchRouter from './routes/phone-search';
import auditRouter from './routes/audit';
import exportRouter from './routes/export';
import adminsRouter from './routes/admins';
import plansRouter from './routes/plans';
import ticketsRouter from './routes/tickets';
import configRouter from './routes/config';
import migrationsRouter from './routes/migrations';
import notificationsRouter from './routes/notifications';
import broadcastsRouter from './routes/broadcasts';
import errorsRouter from './routes/errors';
import { sanitizeInputs, securityHeaders } from './middleware/sanitize';

const app = express();
app.disable('x-powered-by');
app.set('trust proxy', 1);
app.use(securityHeaders);

// Middleware - CORS restricted to admin panel origins only
const allowedOrigins = [
  'http://localhost:5173', // Local dev
  'http://localhost:4173', // Vite preview
  'https://pos-development-7fa10.web.app', // Firebase Hosting
  'https://pos-development-7fa10.firebaseapp.com', // Firebase Hosting alt domain
];

app.use(cors({
  origin: (origin, callback) => {
    // Allow requests with no origin (mobile apps, Postman, etc.)
    if (!origin) return callback(null, true);

    if (allowedOrigins.includes(origin)) {
      callback(null, true);
    } else {
      callback(null, false);
    }
  },
  credentials: true,
}));
// Allow compressed support screenshots up to 5 MB (~7 MB base64 JSON) only on the screenshot upload route
app.use('/client/errors/screenshot', express.json({ limit: '7mb' }));
app.use(express.json({ limit: '1mb' }));
app.use(sanitizeInputs);

// Public health check endpoint (no auth required)
app.get('/health', rateLimit({ keyPrefix: 'health', maxRequests: 60 }), (_req, res) => {
  res.json({ status: 'ok', timestamp: new Date().toISOString() });
});

function sendPublicTicketJwks(_req: express.Request, res: express.Response) {
  try {
    const data = getPublicTicketJwks();
    res.setHeader('Cache-Control', 'public, max-age=300');
    res.json({ success: true, ...data });
  } catch (error) {
    console.error('JWKS export error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to load ticket verification keys',
    });
  }
}

// Public ES256 verification keyset for Android POS TicketVerifier (no private material)
app.get('/pos/jwks', rateLimit({ keyPrefix: 'pos-jwks', maxRequests: 60 }), sendPublicTicketJwks);
app.get('/client/jwks', rateLimit({ keyPrefix: 'pos-jwks', maxRequests: 60 }), sendPublicTicketJwks);

// Authenticated health metrics endpoint
app.get(
  '/health/metrics',
  authenticate,
  rateLimit({ keyPrefix: 'health-metrics', maxRequests: 30 }),
  async (_req, res) => {
    try {
      const start = Date.now();
      const [bizCount, subCount, payCount, adminCount] = await Promise.all([
        db.collection('businesses').count().get(),
        db.collection('subscriptions').count().get(),
        db.collection('subscriptionPayments').count().get(),
        db.collection('admins').count().get(),
      ]);
      const latencyMs = Date.now() - start;
      const mem = process.memoryUsage();

      res.json({
        success: true,
        data: {
          status: 'healthy',
          runtime: process.version,
          region: 'asia-south1',
          firestoreLatencyMs: latencyMs,
          memoryMb: Math.round(mem.rss / (1024 * 1024)),
          counts: {
            businesses: bizCount.data().count,
            subscriptions: subCount.data().count,
            payments: payCount.data().count,
            admins: adminCount.data().count,
          },
          timestamp: new Date().toISOString(),
        },
      });
    } catch (error) {
      console.error('Health metrics error:', error);
      res.status(500).json({
        success: false,
        error: error instanceof Error ? error.message : 'Failed to collect metrics',
      });
    }
  },
);

// Current admin profile
app.get('/me', authenticate, rateLimit({ keyPrefix: 'me', maxRequests: 60 }), (req: any, res) => {
  res.json({ success: true, data: req.admin });
});

// Aggregated dashboard stats (field-projected + short warm-instance cache)
app.get('/stats', authenticate, rateLimit({ keyPrefix: 'stats', maxRequests: 30 }), async (_req, res) => {
  try {
    const now = Date.now();
    const cached = getCachedStats(now);
    if (cached) {
      res.json({ success: true, data: cached });
      return;
    }

    const [subsSnap, bizSnap, paymentsSnap] = await Promise.all([
      db.collection('subscriptions').select('status', 'expiresAt', 'trialEndsAt').get(),
      db.collection('businesses').select('status').get(),
      db.collection('subscriptionPayments').select('currency', 'amountMinor').get(),
    ]);

    const subscriptionCounts = {
      TRIAL: 0,
      PAID: 0,
      EXPIRING: 0,
      FROZEN: 0,
      total: 0,
    };

    const existingSubIds = new Set<string>();
    for (const doc of subsSnap.docs) {
      existingSubIds.add(doc.id);
      const status = computeStatus(doc.data() as any);
      subscriptionCounts.total += 1;
      subscriptionCounts[status] += 1;
    }

    for (const bizDoc of bizSnap.docs) {
      if (existingSubIds.has(bizDoc.id)) continue;
      const bizStatus = (bizDoc.data() as any)?.status;
      if (bizStatus === 'ARCHIVED') continue;
      subscriptionCounts.total += 1;
      subscriptionCounts.TRIAL += 1;
    }

    const revenue: Record<string, number> = {};
    for (const doc of paymentsSnap.docs) {
      const p = doc.data() as any;
      const currency = String(p.currency || 'INR');
      const amountMinor = Number(p.amountMinor || 0);
      revenue[currency] = (revenue[currency] || 0) + amountMinor;
    }

    const data = {
      subscriptionCounts,
      revenue,
      computedAt: new Date(now).toISOString(),
    };
    setCachedStats(data, now);

    res.json({
      success: true,
      data,
    });
  } catch (error) {
    console.error('Stats error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to compute stats',
    });
  }
});

// Android POS User Client routes (regular Firebase Auth business owner/member tokens)
app.use('/client', authenticatePosUser, rateLimit({ keyPrefix: 'client', maxRequests: 60 }), clientRouter);

// Mount admin routers (all require admin authentication + per-group rate limiting)
app.use('/businesses', authenticate, rateLimit({ keyPrefix: 'businesses', maxRequests: 60 }), businessesRouter);
app.use('/users', authenticate, rateLimit({ keyPrefix: 'users', maxRequests: 30 }), usersRouter);
app.use('/businesses', authenticate, rateLimit({ keyPrefix: 'accounts', maxRequests: 30 }), accountsRouter);
app.use('/subscriptions', authenticate, rateLimit({ keyPrefix: 'subscriptions', maxRequests: 60 }), subscriptionsRouter);
app.use('/subscriptions', authenticate, rateLimit({ keyPrefix: 'phone-search', maxRequests: 30 }), phoneSearchRouter);
app.use('/payments', authenticate, rateLimit({ keyPrefix: 'payments', maxRequests: 30 }), paymentsRouter);
app.use('/audit', authenticate, rateLimit({ keyPrefix: 'audit', maxRequests: 40 }), auditRouter);
app.use('/export', authenticate, rateLimit({ keyPrefix: 'export', maxRequests: 5, distributed: true }), exportRouter);
app.use('/admins', authenticate, rateLimit({ keyPrefix: 'admins', maxRequests: 20, distributed: true }), adminsRouter);
app.use('/plans', authenticate, rateLimit({ keyPrefix: 'plans', maxRequests: 40 }), plansRouter);
app.use('/pos', authenticate, rateLimit({ keyPrefix: 'tickets', maxRequests: 30 }), ticketsRouter);
app.use('/config', authenticate, rateLimit({ keyPrefix: 'config', maxRequests: 20 }), configRouter);
app.use('/migrations', authenticate, rateLimit({ keyPrefix: 'migrations', maxRequests: 15, distributed: true }), migrationsRouter);
app.use('/notifications', authenticate, rateLimit({ keyPrefix: 'notifications', maxRequests: 60 }), notificationsRouter);
app.use('/broadcasts', authenticate, rateLimit({ keyPrefix: 'broadcasts', maxRequests: 30 }), broadcastsRouter);
app.use('/errors', authenticate, rateLimit({ keyPrefix: 'errors', maxRequests: 60 }), errorsRouter);

// 404 handler
app.use((_req, res) => {
  res.status(404).json({ success: false, error: 'Endpoint not found' });
});

// Error handler
app.use((err: any, _req: express.Request, res: express.Response, _next: express.NextFunction) => {
  console.error('Unhandled error:', err);
  res.status(500).json({ success: false, error: 'Internal server error' });
});

const phoneHashSecret = defineSecret('PHONE_HASH_SECRET');
const ticketEs256PrivateKey = defineSecret('TICKET_ES256_PRIVATE_KEY');

export const sendPublishedPosBroadcast = functions.region('asia-south1').firestore
  .document(PUSH_JOBS + '/{id}').onCreate((_snapshot, context) => dispatchPushJob(context.params.id));
export const sendScheduledPosBroadcasts = functions.region('asia-south1').pubsub
  .schedule('every 1 minutes').onRun(dispatchDuePushJobs);

export const api = functions
  .runWith({
    secrets: [phoneHashSecret, ticketEs256PrivateKey],
    memory: '512MB',
    timeoutSeconds: 60,
  })
  .region('asia-south1')
  .https
  .onRequest(app);
