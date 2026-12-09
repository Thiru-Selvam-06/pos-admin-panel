import {expect} from 'chai';
import {subscriptionRuleFields} from '../src/lib/subscription-rule-fields';
describe('Firestore subscription date contract', () => {
  it('mirrors ISO dates to epoch milliseconds without changing the original values', () => {
    const value = {expiresAt:'2050-01-01T00:00:00Z'};
    const result = subscriptionRuleFields(value);
    expect(result.expiresAtMs).to.equal(Date.parse(value.expiresAt));
    expect(result).not.to.have.property('trialEndsAtMs');
    expect(value.expiresAt).to.equal('2050-01-01T00:00:00Z');
  });
  it('rejects malformed dates instead of removing expiry enforcement', () => {
    expect(() => subscriptionRuleFields({expiresAt:'invalid'})).to.throw('Invalid subscription date');
  });
});
