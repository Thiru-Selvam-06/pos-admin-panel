import { Hono } from 'hono';
import { cors } from 'hono/cors';
import { logger } from 'hono/logger';
import { secureHeaders } from 'hono/secure-headers';

import me from './routes/me';
import admins from './routes/admins';
import businesses from './routes/businesses';
import plans from './routes/plans';
import subscriptions from './routes/subscriptions';
import payments from './routes/payments';
import audit from './routes/audit';
import pos from './routes/pos';
import exportRoute from './routes/export';

const app = new Hono();

// Global middleware
app.use('*', logger());
app.use('*', secureHeaders());
app.use('*', cors({
  origin: ['http://localhost:5173', 'http://localhost:3000', 'https://*.pages.dev'], // Admin web origins
  allowMethods: ['GET', 'POST', 'PATCH', 'DELETE', 'OPTIONS'],
  allowHeaders: ['Content-Type', 'Authorization'],
  credentials: true
}));

// Health check
app.get('/health', (c) => c.json({ status: 'ok', timestamp: new Date().toISOString() }));

// API v1 routes
const api = new Hono();

api.route('/me', me);
api.route('/admins', admins);
api.route('/businesses', businesses);
api.route('/plans', plans);
api.route('/subscriptions', subscriptions);
api.route('/payments', payments);
api.route('/audit', audit);
api.route('/pos', pos);
api.route('/export', exportRoute);

app.route('/api/v1', api);

// 404 handler
app.notFound((c) => c.json({ error: 'Not found' }, 404));

// Error handler
app.onError((err, c) => {
  console.error('Worker error:', err);
  return c.json({ error: 'Internal server error' }, 500);
});

export default app;