/**
 * Global Error Handler
 * Catches and formats all errors
 */

import type { Context } from 'hono';
import type { Env } from '../index';

export const errorHandler = (err: Error, c: Context<{ Bindings: Env; Variables: { requestId: string } }>) => {
  console.error('Error:', {
    message: err.message,
    stack: err.stack,
    requestId: c.get('requestId'),
  });

  // Handle Zod validation errors
  if (err.name === 'ZodError') {
    return c.json(
      {
        error: {
          code: 'VALIDATION',
          message: 'Invalid request data',
          details: (err as any).errors,
          requestId: c.get('requestId'),
        },
      },
      400
    );
  }

  // Handle known error types
  if ('status' in err && typeof err.status === 'number') {
    return c.json(
      {
        error: {
          code: (err as any).code || err.name,
          message: err.message,
          details: (err as any).details,
          requestId: c.get('requestId') as string,
        },
      },
      err.status as 400 | 401 | 403 | 404 | 409 | 500
    );
  }

  // Default 500 error
  return c.json(
    {
      error: {
        code: 'INTERNAL_ERROR',
        message: c.env.ENVIRONMENT === 'production' 
          ? 'An internal error occurred' 
          : err.message,
        requestId: c.get('requestId'),
      },
    },
    500
  );
};
