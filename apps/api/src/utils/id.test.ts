/**
 * Tests for ID utilities
 */

import { describe, it, expect } from 'vitest';
import { generateId, validateId, validateUUID, generateRandomString, sanitizeId } from './id';

describe('id utilities', () => {
  describe('generateId', () => {
    it('should generate a valid UUID v4', () => {
      const id = generateId();
      
      expect(id).toBeDefined();
      expect(typeof id).toBe('string');
      expect(id).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i);
    });

    it('should generate unique IDs', () => {
      const id1 = generateId();
      const id2 = generateId();
      const id3 = generateId();
      
      expect(id1).not.toBe(id2);
      expect(id2).not.toBe(id3);
      expect(id1).not.toBe(id3);
    });

    it('should generate IDs with correct version and variant bits', () => {
      const id = generateId();
      const parts = id.split('-');
      
      // Version 4 check (13th character should be '4')
      expect(parts[2][0]).toBe('4');
      
      // Variant check (17th character should be 8, 9, a, or b)
      expect(['8', '9', 'a', 'b']).toContain(parts[3][0].toLowerCase());
    });
  });

  describe('validateId', () => {
    it('should validate alphanumeric IDs with hyphens and underscores', () => {
      expect(validateId('abc123')).toBe(true);
      expect(validateId('ABC-123')).toBe(true);
      expect(validateId('test_id_123')).toBe(true);
      expect(validateId('a1b2-c3_d4')).toBe(true);
    });

    it('should validate UUID v4', () => {
      const id = generateId();
      expect(validateId(id)).toBe(true);
    });

    it('should reject invalid IDs', () => {
      expect(validateId('')).toBe(false);
      expect(validateId('invalid id!')).toBe(false);
      expect(validateId('test@example.com')).toBe(false);
      expect(validateId('id with spaces')).toBe(false);
      expect(validateId('id/with/slashes')).toBe(false);
    });

    it('should reject non-string values', () => {
      expect(validateId(null as any)).toBe(false);
      expect(validateId(undefined as any)).toBe(false);
      expect(validateId(123 as any)).toBe(false);
      expect(validateId({} as any)).toBe(false);
    });

    it('should reject IDs longer than 255 characters', () => {
      const longId = 'a'.repeat(256);
      expect(validateId(longId)).toBe(false);
      
      const maxId = 'a'.repeat(255);
      expect(validateId(maxId)).toBe(true);
    });
  });

  describe('validateUUID', () => {
    it('should validate UUID v4 format', () => {
      const id = generateId();
      expect(validateUUID(id)).toBe(true);
    });

    it('should validate lowercase and uppercase UUIDs', () => {
      expect(validateUUID('550e8400-e29b-41d4-a716-446655440000')).toBe(true);
      expect(validateUUID('550E8400-E29B-41D4-A716-446655440000')).toBe(true);
    });

    it('should reject non-UUID formats', () => {
      expect(validateUUID('business_123')).toBe(false);
      expect(validateUUID('not-a-uuid')).toBe(false);
      expect(validateUUID('550e8400-e29b-31d4-a716-446655440000')).toBe(false); // Wrong version
    });

    it('should reject invalid inputs', () => {
      expect(validateUUID('')).toBe(false);
      expect(validateUUID(null as any)).toBe(false);
      expect(validateUUID(undefined as any)).toBe(false);
    });
  });

  describe('generateRandomString', () => {
    it('should generate random string of specified length', () => {
      const str8 = generateRandomString(8);
      const str16 = generateRandomString(16);
      const str32 = generateRandomString(32);
      
      expect(str8.length).toBe(8);
      expect(str16.length).toBe(16);
      expect(str32.length).toBe(32);
    });

    it('should generate alphanumeric strings only', () => {
      const str = generateRandomString(100);
      expect(str).toMatch(/^[A-Za-z0-9]+$/);
    });

    it('should generate unique strings', () => {
      const str1 = generateRandomString(16);
      const str2 = generateRandomString(16);
      const str3 = generateRandomString(16);
      
      expect(str1).not.toBe(str2);
      expect(str2).not.toBe(str3);
      expect(str1).not.toBe(str3);
    });

    it('should handle edge cases', () => {
      expect(generateRandomString(0)).toBe('');
      expect(generateRandomString(1).length).toBe(1);
    });
  });

  describe('sanitizeId', () => {
    it('should remove invalid characters', () => {
      expect(sanitizeId('business@123!')).toBe('business123');
      expect(sanitizeId('test id')).toBe('testid');
      expect(sanitizeId('a!b@c#d$e%f')).toBe('abcdef');
    });

    it('should preserve valid characters', () => {
      expect(sanitizeId('abc123')).toBe('abc123');
      expect(sanitizeId('test-id_123')).toBe('test-id_123');
      expect(sanitizeId('ABC-XYZ_789')).toBe('ABC-XYZ_789');
    });

    it('should trim whitespace', () => {
      expect(sanitizeId('  test-id  ')).toBe('test-id');
      expect(sanitizeId('\ttest\n')).toBe('test');
    });

    it('should truncate to 255 characters', () => {
      const longId = 'a'.repeat(300);
      const sanitized = sanitizeId(longId);
      expect(sanitized.length).toBe(255);
    });

    it('should handle invalid inputs', () => {
      expect(sanitizeId('')).toBe('');
      expect(sanitizeId(null as any)).toBe('');
      expect(sanitizeId(undefined as any)).toBe('');
    });

    it('should handle special characters', () => {
      expect(sanitizeId('test/path/to/resource')).toBe('testpathtoresource');
      expect(sanitizeId('email@example.com')).toBe('emailexamplecom');
      expect(sanitizeId('price: $99.99')).toBe('price9999');
    });
  });
});
