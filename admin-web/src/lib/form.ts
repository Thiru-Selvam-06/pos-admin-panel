import { normalizePhoneE164 } from './phone';

export interface SubscriptionFormValues {
  phone: string;
  plan: string;
  duration: string;
  startDate: string;
  customExpiry?: string;
  amountCharged?: string;
  amountReceived?: string;
}

export type FormErrors = Partial<Record<keyof SubscriptionFormValues, string>>;

export function parseMinorInput(input: string | undefined): number | null {
  if (!input || !input.trim()) return null;
  const value = Number(input);
  if (!Number.isFinite(value) || value < 0) return null;
  return Math.round(value * 100);
}

export function parseStartDate(input: string): number | null {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(input)) return null;
  const parsed = Date.parse(`${input}T00:00:00Z`);
  if (Number.isNaN(parsed)) return null;
  const date = new Date(parsed);
  if (date.toISOString().slice(0, 10) !== input) return null;
  return parsed;
}

export function resolveDurationDays(input: string): number | null {
  const days = Number(input);
  if (!Number.isInteger(days) || days < 1) return null;
  return days;
}

export function validateSubscriptionForm(values: SubscriptionFormValues): {
  errors: FormErrors;
  payload: Record<string, unknown> | null;
} {
  const errors: FormErrors = {};
  const phone = normalizePhoneE164(values.phone);
  if (!phone) errors.phone = 'Enter a valid mobile number.';

  const isTrial = values.plan === 'TRIAL';
  if (!isTrial && values.plan !== 'PRO' && values.plan !== 'ENTERPRISE') {
    errors.plan = 'Choose a plan.';
  }

  const customExpiry = values.duration === 'custom';
  const durationDays = customExpiry ? null : resolveDurationDays(values.duration);
  if (!customExpiry && durationDays === null) errors.duration = 'Choose a valid duration.';

  let expiresAtMs: number | null = null;
  if (customExpiry) {
    expiresAtMs = parseStartDate(values.customExpiry ?? '');
    if (expiresAtMs === null) errors.duration = 'Choose a valid custom expiry date.';
  }

  const startsAtMs = parseStartDate(values.startDate);
  if (startsAtMs === null) errors.startDate = 'Choose a valid start date.';

  const amountChargedMinor = parseMinorInput(values.amountCharged);
  const amountReceivedMinor = parseMinorInput(values.amountReceived);
  if (values.amountCharged && amountChargedMinor === null) errors.amountCharged = 'Enter a valid amount.';
  if (values.amountReceived && amountReceivedMinor === null) errors.amountReceived = 'Enter a valid amount.';
  if (amountChargedMinor !== null && amountReceivedMinor !== null && amountReceivedMinor > amountChargedMinor) {
    errors.amountReceived = 'Amount received cannot exceed the amount charged.';
  }

  if (Object.keys(errors).length > 0) return { errors, payload: null };
  return {
    errors,
    payload: {
      phone,
      planTier: isTrial ? undefined : values.plan,
      isTrial,
      startsAt: values.startDate,
      durationDays: customExpiry ? undefined : durationDays,
      expiresAt: customExpiry && expiresAtMs !== null ? new Date(expiresAtMs).toISOString() : undefined,
      amountChargedMinor: amountChargedMinor ?? undefined,
      amountReceivedMinor: amountReceivedMinor ?? undefined,
    },
  };
}
