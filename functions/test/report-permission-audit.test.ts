import { expect } from 'chai';
import { reportLabels, resolveReports } from '../src/lib/report-policy';

describe('Every Admin report permission boundary', () => {
  for (const key of Object.keys(reportLabels)) {
    it(`${key}: allows the report and honors every parent, exact and wildcard denial`, () => {
      expect(resolveReports({ '*': true })[key].allowed).to.equal(true);
      const denials = new Set(['*', 'pos.*', key]);
      let ancestor = key;
      while (ancestor.includes('.')) {
        ancestor = ancestor.slice(0, ancestor.lastIndexOf('.'));
        denials.add(ancestor);
        denials.add(`${ancestor}.*`);
      }
      for (const denied of denials) {
        const plan = { '*': true, [key]: true, [denied]: false };
        expect(resolveReports(plan)[key].allowed, `${key} escaped ${denied}`).to.equal(false);
        if (denied !== key) {
          expect(resolveReports(plan, { [key]: true })[key].allowed,
            `${key} child override escaped ${denied}`).to.equal(false);
        }
      }
      expect(resolveReports({ '*': true, [key]: false }, { [key]: true })[key].allowed)
        .to.equal(true); // An explicit Admin override may replace that same policy key.
    });
  }
});
