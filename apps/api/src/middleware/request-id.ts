/**
 * Request ID Middleware
 * Generates unique request IDs for tracking and logging
 */

import { createMiddleware } from 'hono/factory';
import { generateId } from '../utils/id';

export const requestId = () => {
  return createMiddleware(async (c, next) => {
    const requestId = generateId();
    c.set('requestId', requestId);
    c.header('X-Request-ID', requestId);
    await next();
  });
};
