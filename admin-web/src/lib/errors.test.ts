import { describe, expect, it } from 'vitest';
import { describeCallableError } from './errors';

describe('describeCallableError', () => {
  it('explains permission denials without leaking internals', () => {
    const error = Object.assign(new Error('permission-denied'), { code: 'functions/permission-denied' });
    expect(describeCallableError(error)).toContain('Administrator access is required');
  });

  it('explains an unavailable backend', () => {
    const error = Object.assign(new Error('unavailable'), { code: 'functions/unavailable' });
    expect(describeCallableError(error)).toContain('service is unavailable');
  });

  it('preserves a server validation message', () => {
    const error = Object.assign(new Error('Enter a valid mobile number'), { code: 'functions/invalid-argument' });
    expect(describeCallableError(error)).toBe('Enter a valid mobile number');
  });

  it('has a safe fallback for unknown errors', () => {
    expect(describeCallableError(new Error('boom'))).toBe('Something went wrong. Please try again.');
  });
});
