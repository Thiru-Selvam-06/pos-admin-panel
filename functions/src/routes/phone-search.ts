import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import { listBusinesses } from '../lib/business-service';
import { hashPhone, hashPhoneLegacy, isValidE164 } from '../lib/phone-hash';
import { buildUnassignedTrialSubscription, computeStatus } from '../lib/subscription-service';
import { db } from '../lib/firebase-admin';

const router = Router();

function digitsOnly(value: string): string {
  return value.replace(/\D/g, '');
}

function phoneMatchesDigits(storedPhone: string | undefined, queryDigits: string): boolean {
  if (!storedPhone || !queryDigits) return false;
  const storedDigits = digitsOnly(storedPhone);
  if (!storedDigits) return false;
  if (storedDigits === queryDigits) return true;
  if (storedDigits.includes(queryDigits)) return true;
  if (queryDigits.length >= 10 && storedDigits.endsWith(queryDigits.slice(-10))) return true;
  if (storedDigits.length >= 10 && queryDigits.endsWith(storedDigits.slice(-10))) return true;
  return false;
}

/**
 * GET /subscriptions/search/phone?phoneE164=...
 * Search businesses & subscriptions flexibly by any phone format (+E.164, 10-digit local, or partial digits),
 * combining server-side phoneIndex hash lookup with normalized business contact matching.
 */
router.get('/search/phone', requireCapability('sub.read'), async (req: AuthenticatedRequest, res) => {
  try {
    const rawQuery = String(req.query.phoneE164 || req.query.query || req.query.phone || req.query.q || '').trim();

    if (!rawQuery) {
      res.status(400).json({ success: false, error: 'Phone number or digits query parameter is required' });
      return;
    }

    const cleanDigits = digitsOnly(rawQuery);
    if (cleanDigits.length < 4) {
      res.status(400).json({
        success: false,
        error: 'Enter at least 4 phone digits to search',
      });
      return;
    }

    const e164Candidates = new Set<string>();
    if (isValidE164(rawQuery)) {
      e164Candidates.add(rawQuery);
    }
    if (cleanDigits.length === 10) {
      e164Candidates.add(`+91${cleanDigits}`);
      e164Candidates.add(`+${cleanDigits}`);
    } else if (cleanDigits.length > 10 && isValidE164(`+${cleanDigits}`)) {
      e164Candidates.add(`+${cleanDigits}`);
    }

    // 1. Check phoneIndex hash records across candidate E.164 variants
    const matchedBusinessIds = new Set<string>();
    for (const candidate of e164Candidates) {
      const hmacHash = hashPhone(candidate);
      let indexDoc = await db.collection('subscriptionPhoneIndex').doc(hmacHash).get();
      if (!indexDoc.exists) {
        const legacyHash = hashPhoneLegacy(candidate);
        indexDoc = await db.collection('subscriptionPhoneIndex').doc(legacyHash).get();
      }
      const indexedBizId = indexDoc.exists ? String(indexDoc.data()?.businessId || '').trim() : '';
      if (indexedBizId) {
        matchedBusinessIds.add(indexedBizId);
      }
    }

    // 2. Load businesses and match normalized phone digits (handles Android local 10-digit & +E.164)
    const bizList = await listBusinesses({ limit: 100 });
    const matchedBusinesses = bizList.items.filter(
      (biz) => matchedBusinessIds.has(biz.id) || phoneMatchesDigits(biz.phone, cleanDigits),
    );

    for (const bizId of matchedBusinessIds) {
      if (!matchedBusinesses.some((b) => b.id === bizId)) {
        const extraSnap = await db.collection('businesses').doc(bizId).get();
        if (extraSnap.exists) {
          const raw = extraSnap.data() as Record<string, unknown>;
          matchedBusinesses.push({
            id: extraSnap.id,
            name: String(raw.displayName || raw.name || raw.businessPhone || extraSnap.id),
            displayName: typeof raw.displayName === 'string' ? raw.displayName : undefined,
            legalName: typeof raw.legalName === 'string' ? raw.legalName : undefined,
            phone: String(raw.phone || raw.businessPhone || raw.ownerPhone || '') || undefined,
            ownerEmail: String(raw.ownerEmail || ''),
            ownerUid: typeof raw.ownerUid === 'string' ? raw.ownerUid : undefined,
            accountId: typeof raw.accountId === 'string' ? raw.accountId : undefined,
            planTier: typeof raw.planTier === 'string' ? raw.planTier : undefined,
            status: (raw.status as any) || 'ACTIVE',
            createdAt: String(raw.createdAt || new Date().toISOString()),
            updatedAt: String(raw.updatedAt || new Date().toISOString()),
            createdBy: String(raw.createdBy || 'system'),
          });
        }
      }
    }

    if (matchedBusinesses.length === 0) {
      res.status(404).json({
        success: false,
        error: `No businesses or subscriptions matched "${rawQuery}"`,
      });
      return;
    }

    const matches = await Promise.all(
      matchedBusinesses.map(async (business) => {
        const subDoc = await db.collection('subscriptions').doc(business.id).get();
        if (subDoc.exists) {
          const data = subDoc.data() as any;
          return {
            business,
            subscription: {
              id: subDoc.id,
              ...data,
              isUnassignedTrial: false,
              status: computeStatus(data),
            },
          };
        }
        const rawBizSnap = await db.collection('businesses').doc(business.id).get();
        const trialSub = buildUnassignedTrialSubscription(
          business.id,
          rawBizSnap.exists ? rawBizSnap.data() : undefined,
        );
        return {
          business,
          subscription: trialSub,
        };
      }),
    );

    const primarySub = matches[0].subscription;
    res.json({
      success: true,
      data: {
        ...primarySub,
        business: matches[0].business,
        subscription: primarySub,
        matches,
      },
    });
  } catch (error) {
    console.error('Phone search error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to search by phone',
    });
  }
});

export default router;
