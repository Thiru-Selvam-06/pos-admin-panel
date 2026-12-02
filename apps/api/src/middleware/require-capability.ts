/**
 * Require Capability Middleware
 * Checks if current admin has required capabilities
 */

import { createMiddleware } from 'hono/factory';
import type { Env } from '../index';
import type { AuthContext } from './auth';
import { ForbiddenError } from '../utils/errors';
import { hasCapability, hasAllCapabilities, type Capability } from '@pos-admin/shared';

/**
 * Require a single capability
 */
export function requireCapability(capability: Capability) {
  return createMiddleware<{
    Bindings: Env;
    Variables: { auth: AuthContext; requestId: string };
  }>(async (c, next) => {
    const { admin } = c.get('auth');
    
    if (!hasCapability(admin.capabilities, capability)) {
      throw new ForbiddenError(`Missing required capability: ${capability}`);
    }
    
    await next();
  });
}

/**
 * Require all of multiple capabilities
 */
export function requireAllCapabilities(capabilities: Capability[]) {
  return createMiddleware<{
    Bindings: Env;
    Variables: { auth: AuthContext; requestId: string };
  }>(async (c, next) => {
    const { admin } = c.get('auth');
    
    if (!hasAllCapabilities(admin.capabilities, capabilities)) {
      throw new ForbiddenError('Missing required capabilities');
    }
    
    await next();
  });
}
