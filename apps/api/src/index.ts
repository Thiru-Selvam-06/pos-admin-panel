/**
 * POS Admin Panel API - Cloudflare Worker
 * 
 * Main entry point
 */

import { Hono } from 'hono';
import { cors } from 'hono/cors';
import { logger } from 'hono/logger';
import { secureHeaders } from 'hono/secure-headers';

import { authMiddleware } from './middleware/auth';
import { errorHandler } from './middleware/error-handler';
import { requestId } from './middleware/request-id';

// Routes
import { sessionRoutes } from './routes/session';
import { adminRoutes } from './routes/admins';
import { businessRoutes } from './routes/businesses';
import { subscriptionRoutes } from './routes/subscriptions';
import { planRoutes } from './routes/plans';
import { paymentRoutes } from './routes/payments';
import { statsRoutes } from './routes/stats';
import { auditRoutes } from './routes/audit';
import { posRoutes } from './routes/pos';

// Environment bindings
export interface Env {
  ENVIRONMENT: 'development' | 'production';
  FIREBASE_SERVICE_ACCOUNT_JSON: string;
  FIREBASE_PROJECT_ID: string;
  FIREBASE_IDENTITY_PROJECT_ID: string;
  FIREBASE_API_KEY: string;
  TICKET_SIGNING_PRIVATE_KEY_JWK: string;
  TICKET_SIGNING_KEY_ID: string;
  CACHE?: KVNamespace;
  RATE_LIMITER?: DurableObjectNamespace;
}

// Import AuthContext type
import type { AuthContext } from './middleware/auth';

// Create Hono app
const app = new Hono<{ Bindings: Env; Variables: { requestId: string } }>();

// Global middleware
app.use('*', logger());
app.use('*', requestId());
app.use('*', secureHeaders({
  contentSecurityPolicy: {
    defaultSrc: ["'self'"],
    scriptSrc: ["'self'"],
    styleSrc: ["'self'", "'unsafe-inline'"],
    imgSrc: ["'self'", 'data:', 'https:'],
    connectSrc: ["'self'"],
    frameSrc: ["'none'"],
  },
  xFrameOptions: 'DENY',
  referrerPolicy: 'no-referrer',
}));

// CORS - same origin only (admin web served by same Worker)
app.use('/api/*', cors({
  origin: (origin) => {
    // Allow same-origin requests
    return origin;
  },
  allowMethods: ['GET', 'POST', 'PATCH', 'DELETE', 'OPTIONS'],
  allowHeaders: ['Authorization', 'Content-Type'],
  maxAge: 86400,
}));

// Health check
app.get('/health', (c) => {
  return c.json({
    status: 'ok',
    timestamp: new Date().toISOString(),
    environment: c.env.ENVIRONMENT,
  });
});

// API v1 routes
const api = new Hono<{ Bindings: Env; Variables: { requestId: string; auth: AuthContext } }>();

// Apply auth middleware to all API routes
api.use('*', authMiddleware);

// Mount route handlers
api.route('/me', sessionRoutes);
api.route('/admins', adminRoutes);
api.route('/businesses', businessRoutes);
api.route('/subscriptions', subscriptionRoutes);
api.route('/plans', planRoutes);
api.route('/payments', paymentRoutes);
api.route('/stats', statsRoutes);
api.route('/audit', auditRoutes);
api.route('/pos', posRoutes);

// Mount API under /api/v1
app.route('/api/v1', api);

// 404 handler
app.notFound((c) => {
  return c.json({
    error: {
      code: 'NOT_FOUND',
      message: 'Endpoint not found',
      requestId: c.get('requestId') as string || 'unknown',
    },
  }, 404);
});

// Error handler
app.onError(errorHandler);

export default app;
