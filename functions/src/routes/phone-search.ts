import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import { hashPhone, hashPhoneLegacy, isValidE164 } from '../lib/phone-hash';
import { computeStatus } from '../lib/subscription-service';
import { db } from '../lib/firebase-admin';

const router = Router();

/**
 * GET /subscriptions/search/phone?phoneE164=+918072167070
 * Search subscription by phone number (server-side HMAC-SHA-256 hashing)
 */
router.get('/search/phone', requireCapability('sub.read'), async (req: AuthenticatedRequest, res) => {
  try {
    const { phoneE164 } = req.query;

    if (!phoneE164 || typeof phoneE164 !== 'string') {
      res.status(400).json({ success: false, error: 'phoneE164 query parameter is required' });
      return;
    }

    if (!isValidE164(phoneE164)) {
      res.status(400).json({
        success: false,
        error: 'Phone must be in E.164 format (e.g., +918072167070)',
      });
      return;
    }

    // Primary HMAC-SHA-256 lookup with legacy SHA-256 fallback
    const hmacHash = hashPhone(phoneE164);
    let indexDoc = await db.collection('subscriptionPhoneIndex').doc(hmacHash).get();

    if (!indexDoc.exists) {
      const legacyHash = hashPhoneLegacy(phoneE164);
      indexDoc = await db.collection('subscriptionPhoneIndex').doc(legacyHash).get();
    }

    if (!indexDoc.exists) {
      res.status(404).json({ success: false, error: 'No subscription found for this phone number' });
      return;
    }

    const indexData = indexDoc.data();
    const businessId = indexData?.businessId;

    if (!businessId) {
      res.status(404).json({ success: false, error: 'Invalid phone index data' });
      return;
    }

    const subDoc = await db.collection('subscriptions').doc(businessId).get();

    if (!subDoc.exists) {
      res.status(404).json({ success: false, error: 'Subscription not found' });
      return;
    }

    const data = subDoc.data() as any;
    const subscription = {
      id: subDoc.id,
      ...data,
      status: computeStatus(data),
    };

    res.json({ success: true, data: subscription });
  } catch (error) {
    console.error('Phone search error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to search by phone',
    });
  }
});

export default router;
