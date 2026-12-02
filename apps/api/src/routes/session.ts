/**
 * Session Routes
 * GET /me - Get current admin info
 */

import { Hono } from 'hono';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';

export const sessionRoutes = new Hono<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>();

/**
 * GET /me
 * Returns current admin information
 */
sessionRoutes.get('/', async (c) => {
  const { admin } = c.get('auth');
  
  return c.json(admin);
});
