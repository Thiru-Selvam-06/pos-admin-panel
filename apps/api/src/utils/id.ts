/**
 * ID Generation Utilities
 * Generates unique IDs with prefixes
 */

/**
 * Generate a UUID v4
 */
export function generateId(): string {
  return crypto.randomUUID();
}

/**
 * Generate a nanoid-style ID
 * Uses crypto.randomUUID for uniqueness
 */
export function generateNanoId(): string {
  return crypto.randomUUID().replace(/-/g, '');
}

/**
 * Validate an ID format
 * Accepts alphanumeric characters, hyphens, and underscores
 * Maximum length: 255 characters
 */
export function validateId(id: string): boolean {
  if (typeof id !== 'string') return false;
  if (id.length === 0 || id.length > 255) return false;
  return /^[A-Za-z0-9_-]+$/.test(id);
}

/**
 * Validate UUID v4 format
 */
export function validateUUID(uuid: string): boolean {
  if (typeof uuid !== 'string') return false;
  const uuidRegex = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
  return uuidRegex.test(uuid);
}

/**
 * Generate a random alphanumeric string of specified length
 */
export function generateRandomString(length: number): string {
  if (length <= 0) return '';
  const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789';
  let result = '';
  const randomValues = new Uint8Array(length);
  crypto.getRandomValues(randomValues);
  for (let i = 0; i < length; i++) {
    result += chars[randomValues[i] % chars.length];
  }
  return result;
}

/**
 * Sanitize an ID by removing invalid characters
 * Preserves alphanumeric, hyphens, and underscores
 * Truncates to 255 characters
 */
export function sanitizeId(input: string | null | undefined): string {
  if (!input || typeof input !== 'string') return '';
  // Remove invalid characters (keep alphanumeric, hyphen, underscore)
  const sanitized = input.replace(/[^A-Za-z0-9_-]/g, '');
  // Trim whitespace
  const trimmed = sanitized.trim();
  // Truncate to 255 characters
  return trimmed.slice(0, 255);
}