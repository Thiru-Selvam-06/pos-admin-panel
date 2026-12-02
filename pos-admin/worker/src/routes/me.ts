import { Hono } from 'hono';
import { authMiddleware } from '../middleware/auth';
import { AuthVariables } from '../middleware/auth';

const me = new Hono<{ Variables: AuthVariables }>();

// GET /api/v1/me - Get current admin profile
me.get('/', authMiddleware, async (c) => {
  const admin = c.get('admin');
  const capabilities = c.get('capabilities');
  
  return c.json({
    data: {
      id: admin.id,
      email: admin.email,
      displayName: admin.displayName,
      role: admin.role,
      capabilities,
      status: admin.status,
      createdAt: admin.createdAt.toMillis(),
      lastLoginAt: admin.lastLoginAt?.toMillis()
    }
  });
});

export default me;