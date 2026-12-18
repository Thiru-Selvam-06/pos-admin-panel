import {expect} from 'chai';
import {subscriptionRuleFields, subscriptionRuleCapabilities} from '../src/lib/subscription-rule-fields';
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
  it('preserves wildcard grants together with explicit module and report denials', () => {
    const policy = {'*': true, 'pos.expenses': false, 'pos.reports.finance_accounting': false};
    const result = subscriptionRuleCapabilities(policy);
    expect(result).to.deep.equal(policy);
    expect(result).not.to.equal(policy);
    expect(subscriptionRuleCapabilities({})).to.deep.equal({});
    expect(subscriptionRuleCapabilities([])).to.deep.equal([]);
    expect(subscriptionRuleCapabilities(['pos.billing'])).to.deep.equal(['pos.billing']);
    expect(subscriptionRuleCapabilities(undefined)).to.equal(undefined);
  });
});
