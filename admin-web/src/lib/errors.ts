/** Turns callable-function errors into honest, non-misleading user messages. */
export function describeCallableError(error: unknown): string {
  const code = typeof (error as { code?: unknown })?.code === 'string'
    ? String((error as { code: string }).code)
    : '';
  const message = error instanceof Error ? error.message : '';

  if (code.includes('permission-denied') || code.includes('unauthenticated')) {
    return 'Administrator access is required for this action. Ask your project owner to provision the admin claim.';
  }
  if (code.includes('unavailable') || code.includes('deadline-exceeded')) {
    return 'The admin service is unavailable. Please try again in a moment.';
  }
  if (code.startsWith('functions/') && message) return message;
  return 'Something went wrong. Please try again.';
}
