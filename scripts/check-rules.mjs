#!/usr/bin/env node
// scripts/check-rules.mjs
// Enforces the project rules mechanically. Owned by the ORCHESTRATOR.
// Run from the repo root:   node scripts/check-rules.mjs [--agent a|b|o] [--base origin/main]
// Exit code 0 = all checks passed, 1 = at least one failure.
// Agents must paste this script's output into docs/evidence/<ISSUE-ID>.md.

import { execSync } from 'node:child_process';
import { existsSync, readFileSync, readdirSync, statSync } from 'node:fs';
import { join, basename } from 'node:path';

const args = process.argv.slice(2);
const opt = (name, dflt) => {
  const i = args.indexOf(name);
  return i >= 0 && args[i + 1] ? args[i + 1] : dflt;
};
const AGENT = opt('--agent', null);          // a | b | o (orchestrator) | null = skip ownership check
const BASE = opt('--base', 'origin/main');

// ---- configuration (change only via the orchestrator) ---------------------
const OWNERSHIP = {
  a: ['apps/api/', 'firebase/pos-control/', 'docs/evidence/', 'docs/requests/'],
  b: ['pos-admin/admin-web/', 'apps/android-kit/', 'tests/e2e/', 'docs/evidence/', 'docs/requests/'],
  o: ['contract/', 'packages/shared/', 'docs/', 'scripts/', '.github/', 'CODEOWNERS'],
};
// Contract operations intentionally not built in V1 (METHOD path). Everything else must exist.
const DEFERRED = ['POST /plans/{id}/rollout', 'GET /rollouts/{id}', 'POST /pos/ownership-check'];
const RULES_FILE = 'firebase/pos-control/firestore.rules';
const CONTRACT = 'contract/openapi.yaml';
const ROUTES_DIR = 'apps/api/src/routes';
// ---------------------------------------------------------------------------

const results = [];
const pass = (name, detail = '') => results.push({ ok: true, name, detail });
const fail = (name, detail = '') => results.push({ ok: false, name, detail });
const sh = (cmd) => {
  try { return execSync(cmd, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }); }
  catch { return null; }
};
const read = (p) => (existsSync(p) ? readFileSync(p, 'utf8') : null);
const walk = (dir, filter) => {
  if (!existsSync(dir)) return [];
  const out = [];
  for (const n of readdirSync(dir)) {
    const p = join(dir, n);
    if (n === 'node_modules' || n === 'dist' || n === 'build') continue;
    if (statSync(p).isDirectory()) out.push(...walk(p, filter));
    else if (!filter || filter(p)) out.push(p);
  }
  return out;
};
const norm = (p) => p.replace(/\\/g, '/');

// 1. Folder ownership -------------------------------------------------------
if (AGENT) {
  const allowed = OWNERSHIP[AGENT];
  if (!allowed) {
    fail('ownership', `unknown agent "${AGENT}" (use a, b or o)`);
  } else {
    const changed = new Set();
    for (const base of [BASE, 'main']) {
      const d = sh(`git diff --name-only ${base}`);
      if (d !== null) { d.split('\n').filter(Boolean).forEach((f) => changed.add(norm(f))); break; }
    }
    (sh('git ls-files --others --exclude-standard') || '').split('\n').filter(Boolean)
      .forEach((f) => changed.add(norm(f)));
    const bad = [...changed].filter((f) => !allowed.some((a) => f === a || f.startsWith(a)));
    bad.length
      ? fail('ownership', `agent ${AGENT} changed files outside its folders:\n    ${bad.join('\n    ')}`)
      : pass('ownership', `${changed.size} changed file(s), all inside agent ${AGENT}'s folders`);
  }
}

// 2. Secrets not tracked ----------------------------------------------------
{
  const tracked = sh('git ls-files');
  if (tracked === null) fail('secrets', 'not a git repository');
  else {
    const bad = tracked.split('\n').filter(Boolean).filter((f) => {
      const n = basename(f).toLowerCase();
      if (n.endsWith('.example') || n.includes('.example.')) return false;
      return n === '.dev.vars' || n.startsWith('.env') || n.endsWith('.pem') || n.endsWith('.key') ||
             /^service-?account.*\.json$/.test(n);
    });
    bad.length ? fail('secrets', `tracked secret-like files:\n    ${bad.join('\n    ')}`)
               : pass('secrets', 'no secret-like files tracked');
  }
}

// 3. pos-control Firestore rules deny everything ----------------------------
{
  const r = read(RULES_FILE);
  if (!r) fail('pos-control rules', `${RULES_FILE} does not exist`);
  else {
    const code = r.replace(/\/\/.*$/gm, '');
    const deny = /match\s*\/\{document=\*\*\}\s*\{\s*allow\s+read\s*,\s*write\s*:\s*if\s+false\s*;?\s*\}/.test(code);
    const loose = /if\s+true|request\.auth\s*!=\s*null/.test(code);
    deny && !loose ? pass('pos-control rules', 'deny-all, no permissive rule')
                   : fail('pos-control rules', 'must contain only: match /{document=**} { allow read, write: if false; }');
  }
}

// 4. Locked constants and forbidden leftovers --------------------------------
{
  const c = read('packages/shared/src/constants.ts');
  if (!c) fail('constants', 'packages/shared/src/constants.ts missing');
  else {
    const t = /TRIAL_DAYS\s*=\s*7\b/.test(c);
    const o = /OFFLINE_MAX_HOURS\s*=\s*72\b/.test(c);
    const e = /EXPIRING_DAYS\s*=\s*7\b/.test(c);
    t && o && e ? pass('constants', 'TRIAL_DAYS=7, OFFLINE_MAX_HOURS=72, EXPIRING_DAYS=7')
                : fail('constants', `missing or wrong: ${[!t && 'TRIAL_DAYS=7', !o && 'OFFLINE_MAX_HOURS=72', !e && 'EXPIRING_DAYS=7'].filter(Boolean).join(', ')}`);
  }
  const src = [...walk('apps/api/src', (p) => p.endsWith('.ts') && !p.endsWith('.test.ts')),
               ...walk('apps/android-kit/src', (p) => p.endsWith('.kt'))];
  const hits = [];
  for (const f of src) {
    const txt = read(f);
    txt.split('\n').forEach((line, i) => {
      if (/kid\s*:\s*['"]default['"]/.test(line)) hits.push(`${norm(f)}:${i + 1} hardcoded kid`);
      if (/\bFREE\b/.test(line) && /(enum|state|State)/.test(line)) hits.push(`${norm(f)}:${i + 1} FREE state is not in the blueprint`);
      if (/\b(14|7)\s*\*\s*24\s*\*\s*(60|3600)/.test(line)) hits.push(`${norm(f)}:${i + 1} hardcoded day math (use shared constants)`);
    });
  }
  hits.length ? fail('forbidden leftovers', hits.join('\n    ')) : pass('forbidden leftovers', 'none found');
}

// 5. No duplicated audit helper in route files ---------------------------------
{
  const files = walk(ROUTES_DIR, (p) => p.endsWith('.ts') && !p.endsWith('.test.ts'));
  const dup = files.filter((f) => /(function\s+logAudit|const\s+logAudit\s*=)/.test(read(f))).map(norm);
  dup.length ? fail('single audit helper', `local logAudit defined in:\n    ${dup.join('\n    ')}\n    Use services/audit-logger.ts (writes audit in the same commit).`)
             : pass('single audit helper', 'no local copies');
}

// 6. Contract <-> routes match ----------------------------------------------
{
  const y = read(CONTRACT);
  if (!y) fail('contract coverage', `${CONTRACT} missing`);
  else {
    const normPath = (p) => p.replace(/\{[^}]+\}/g, ':p').replace(/:[A-Za-z_][\w]*/g, ':p').replace(/\/+$/, '') || '/';
    const ops = [];
    let inPaths = false, cur = null;
    for (const line of y.split('\n')) {
      if (/^paths:\s*$/.test(line)) { inPaths = true; continue; }
      if (inPaths && /^\S/.test(line)) inPaths = false;
      if (!inPaths) continue;
      const p = line.match(/^ {2}(\/[^\s:]*):\s*$/);
      if (p) { cur = p[1]; continue; }
      const m = line.match(/^ {4}(get|post|put|patch|delete):\s*$/);
      if (m && cur) ops.push({ key: `${m[1].toUpperCase()} ${cur}`, method: m[1], path: normPath(cur) });
    }
    const routeOps = [];
    for (const f of walk(ROUTES_DIR, (p) => p.endsWith('.ts') && !p.endsWith('.test.ts'))) {
      const base = basename(f, '.ts');
      const prefix = base === 'session' ? '/me' : `/${base}`;
      // Path must start with "/" so Hono's c.get('auth') / c.get('requestId') are not counted as routes.
      for (const m of read(f).matchAll(/\.(get|post|put|patch|delete)\(\s*['"`](\/[^'"`]*)['"`]/g)) {
        const rp = m[2] === '/' ? '' : m[2];
        routeOps.push({ method: m[1], cands: [normPath(prefix + rp), normPath(rp || '/')], file: norm(f), raw: m[2] });
      }
    }
    const has = (op) => routeOps.some((r) => r.method === op.method && r.cands.includes(op.path));
    const missing = ops.filter((o) => !has(o) && !DEFERRED.includes(o.key)).map((o) => o.key);
    const extra = routeOps.filter((r) => !ops.some((o) => o.method === r.method && r.cands.includes(o.path)))
      .map((r) => `${r.method.toUpperCase()} ${r.raw} (${r.file})`);
    const msgs = [];
    if (missing.length) msgs.push(`in contract, no route:\n    ${missing.join('\n    ')}`);
    if (extra.length) msgs.push(`route not in contract:\n    ${extra.join('\n    ')}`);
    msgs.length ? fail('contract coverage', msgs.join('\n  '))
                : pass('contract coverage', `${ops.length} contract operations; ${DEFERRED.length} deferred; ${routeOps.length} routes`);
  }
}

// 7. Banned words in evidence files -----------------------------------------
{
  const ev = walk('docs/evidence', (p) => p.endsWith('.md'));
  const bad = [];
  for (const f of ev) {
    read(f).split('\n').forEach((line, i) => {
      if (/\b(production[- ]ready|fully complete|all (tests )?pass(ing)?\b(?!.*\d))/i.test(line)) bad.push(`${norm(f)}:${i + 1}`);
    });
  }
  bad.length ? fail('evidence wording', `claims without numbers:\n    ${bad.join('\n    ')}`)
             : pass('evidence wording', `${ev.length} evidence file(s) checked`);
}

// ---- report ------------------------------------------------------------------
let failed = 0;
for (const r of results) {
  console.log(`${r.ok ? 'PASS' : 'FAIL'}  ${r.name}${r.detail ? `\n  ${r.detail}` : ''}`);
  if (!r.ok) failed++;
}
console.log(`\n${results.length - failed}/${results.length} checks passed`);
process.exit(failed ? 1 : 0);
