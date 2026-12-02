/**
 * Verifies that the admin platform additions did not alter the original Mark OS
 * Firestore rules or remove any original index. Run from the repository root:
 *   node scripts/verify-merge.js
 */
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const read = (p) => fs.readFileSync(path.join(root, p), 'utf8');
const norm = (s) => s.replace(/\r\n/g, '\n').trimEnd();

const originalRules = norm(read('darkzhop_extracted/firestore.rules'));
const mergedRules = norm(read('firestore.rules'));
const adminMarker = mergedRules.indexOf('    // ADMIN SUBSCRIPTION PLATFORM');
const separator = '    // -------------------------------------------------------------------------';
const start = mergedRules.lastIndexOf(separator, adminMarker) + separator.length + 1;
const end = mergedRules.indexOf('    // SHARED ZERO-TRUST HELPERS', adminMarker);
const rulesWithoutAdmin = mergedRules.slice(0, start) + mergedRules.slice(end);
const rulesPreserved = adminMarker >= 0 && rulesWithoutAdmin === originalRules;

const originalIndexes = JSON.parse(read('darkzhop_extracted/firestore.indexes.json')).indexes;
const mergedIndexes = JSON.parse(read('firestore.indexes.json')).indexes;
const key = (i) => JSON.stringify(i);
const missingIndexes = originalIndexes.filter((i) => !mergedIndexes.some((m) => key(m) === key(i)));

console.log(`RULES_ORIGINAL_PRESERVED=${rulesPreserved}`);
console.log(`ORIGINAL_INDEXES=${originalIndexes.length}`);
console.log(`MERGED_INDEXES=${mergedIndexes.length}`);
console.log(`ORIGINAL_INDEXES_PRESERVED=${missingIndexes.length === 0}`);
if (missingIndexes.length) console.log(`MISSING_INDEXES=${JSON.stringify(missingIndexes)}`);
if (!rulesPreserved || missingIndexes.length) process.exitCode = 1;
