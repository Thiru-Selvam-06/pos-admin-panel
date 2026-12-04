/**
 * Worker CPU benchmark (local workerd via miniflare).
 *
 * Measures the three CPU costs that determine whether the Worker stays under the
 * free-plan 10 ms/request budget (Section 17 target: p99 < 8 ms):
 *
 *   1. Framework overhead   — wall time of GET /health through the real Hono app bundle
 *   2. Token verification   — RS256 import + verify per request (paid on EVERY authenticated call)
 *   3. Ticket signing       — ES256 P-256 sign (the heaviest per-request operation, /pos/ticket)
 *
 * Methodology note: workerd's wall time for pure-compute work approximates CPU time
 * (no I/O wait is involved in the measured paths). This is a LOCAL measurement.
 * Production confirmation is a manual gate:
 *   npx wrangler deploy && npx wrangler tail --format json   → inspect "cpuTime" (µs)
 */

import { execSync } from 'node:child_process';
import { existsSync, rmSync } from 'node:fs';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const apiRoot = resolve(here, '..');
const outdir = resolve(apiRoot, '.wrangler-bench');

function dirname(p) { return resolve(p, '..'); }

// ---------- 1. Bundle the worker exactly as wrangler would ----------
const entry = resolve(apiRoot, 'src/index.ts');
const bundled = resolve(outdir, 'index.js');

if (!existsSync(bundled)) {
  console.log('Bundling worker (wrangler dry-run)...');
  execSync(`npx wrangler deploy --dry-run --outdir ${JSON.stringify(outdir)} --config wrangler.toml`, {
    cwd: apiRoot,
    stdio: 'inherit',
  });
}

const { Miniflare } = await import('miniflare');

const mf = new Miniflare({
  modules: true,
  scriptPath: bundled,
  compatibilityDate: '2024-01-01',
  compatibilityFlags: ['nodejs_compat'],
  bindings: {
    ENVIRONMENT: 'development',
    FIREBASE_PROJECT_ID: 'bench-project',
    FIREBASE_IDENTITY_PROJECT_ID: 'bench-project',
    FIREBASE_API_KEY: 'demo-key',
    FIREBASE_SERVICE_ACCOUNT_JSON: JSON.stringify({
      client_email: 'bench@bench-project.iam.gserviceaccount.com',
      private_key: 'not-used-in-bench',
    }),
    TICKET_SIGNING_KEY_ID: 'bench-kid',
    TICKET_SIGNING_PRIVATE_KEY_JWK: 'not-used-in-bench',
  },
});

// ---------- 2. Stats helpers ----------
function stats(samples) {
  const sorted = [...samples].sort((a, b) => a - b);
  const n = sorted.length;
  const sum = sorted.reduce((a, b) => a + b, 0);
  return {
    n,
    p50: sorted[Math.floor(n * 0.5)],
    p95: sorted[Math.floor(n * 0.95)],
    p99: sorted[Math.min(n - 1, Math.floor(n * 0.99))],
    mean: sum / n,
    max: sorted[n - 1],
  };
}

function fmt(s) {
  return `p50=${s.p50.toFixed(2)}ms  p95=${s.p95.toFixed(2)}ms  p99=${s.p99.toFixed(2)}ms  mean=${s.mean.toFixed(2)}ms  max=${s.max.toFixed(2)}ms  (n=${s.n})`;
}

// ---------- 3. Bench: framework overhead (/health through the real app) ----------
async function benchHealth() {
  const WARMUP = 25;
  const RUNS = 400;
  for (let i = 0; i < WARMUP; i++) {
    const res = await mf.dispatchFetch('http://localhost:8787/health');
    await res.arrayBuffer();
  }
  const samples = [];
  for (let i = 0; i < RUNS; i++) {
    const t0 = performance.now();
    const res = await mf.dispatchFetch('http://localhost:8787/health');
    await res.arrayBuffer();
    samples.push(performance.now() - t0);
  }
  return stats(samples);
}

// ---------- 4. Bench: crypto primitives inside the SAME runtime ----------
const CRYPTO_WORKER = `
export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const runs = Number(url.searchParams.get('runs') || '200');
    const mode = url.searchParams.get('mode') || 'es256';

    // ~600-byte payload, the size of a real ticket payload
    const data = new TextEncoder().encode(JSON.stringify({
      v: 1, kid: 'bench-kid', bid: 'biz_bench0001', planId: 'basic', planVersion: 1,
      state: 'PAID',
      capabilities: { 'inventory.enabled': true, 'customers.enabled': true, 'reports.enabled': false, 'api.enabled': false },
      limits: { deviceLimit: 2, userLimit: 5 },
      issuedAt: '2026-12-01T10:00:00Z', validUntil: '2026-12-04T10:00:00Z',
      mustSyncBefore: '2026-12-04T10:00:00Z', freezeAt: null, nonce: 'bench-nonce-0123456789',
    }));

    if (mode === 'es256') {
      const kp = await crypto.subtle.generateKey({ name: 'ECDSA', namedCurve: 'P-256' }, true, ['sign', 'verify']);
      // Warmup (key import + JIT)
      for (let i = 0; i < 10; i++) await crypto.subtle.sign({ name: 'ECDSA', hash: 'SHA-256' }, kp.privateKey, data);
      const samples = [];
      for (let i = 0; i < runs; i++) {
        const t0 = performance.now();
        await crypto.subtle.sign({ name: 'ECDSA', hash: 'SHA-256' }, kp.privateKey, data);
        samples.push(performance.now() - t0);
      }
      return Response.json({ mode, samples });
    }

    if (mode === 'rs256') {
      const kp = await crypto.subtle.generateKey({ name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-256' }, true, ['sign', 'verify']);
      const sig = await crypto.subtle.sign('RSASSA-PKCS1-v1_5', kp.privateKey, data);
      for (let i = 0; i < 10; i++) await crypto.subtle.verify('RSASSA-PKCS1-v1_5', kp.publicKey, sig, data);
      const samples = [];
      for (let i = 0; i < runs; i++) {
        const t0 = performance.now();
        await crypto.subtle.verify('RSASSA-PKCS1-v1_5', kp.publicKey, sig, data);
        samples.push(performance.now() - t0);
      }
      return Response.json({ mode, samples });
    }

    return new Response('bad mode', { status: 400 });
  },
};
`;

async function benchCrypto(mode) {
  const mfCrypto = new Miniflare({
    modules: true,
    script: CRYPTO_WORKER,
    compatibilityDate: '2024-01-01',
  });
  const res = await mfCrypto.dispatchFetch(`http://localhost:8788/bench?mode=${mode}&runs=300`);
  const { samples } = await res.json();
  await mfCrypto.dispose();
  return stats(samples);
}

// ---------- 5. Run + report ----------
const health = await benchHealth();
const rs256 = await benchCrypto('rs256');
const es256 = await benchCrypto('es256');
await mf.dispose();

console.log('\n================ Worker CPU benchmark (local workerd) ================');
console.log(`GET /health (Hono framework overhead, no I/O):  ${fmt(health)}`);
console.log(`RS256 token verify (per authenticated request):  ${fmt(rs256)}`);
console.log(`ES256 ticket sign (per /pos/ticket request):     ${fmt(es256)}`);
console.log('----------------------------------------------------------------------');
const worstAuthed = health.p99 + rs256.p99;         // typical authenticated read path
const worstTicket = health.p99 + rs256.p99 + es256.p99; // ticket issuance path
console.log(`Estimated authed-read path:   p99 ≈ ${worstAuthed.toFixed(2)} ms  (budget 10 ms, target 8 ms)`);
console.log(`Estimated ticket-issue path:  p99 ≈ ${worstTicket.toFixed(2)} ms  (budget 10 ms, target 8 ms)`);
console.log('NOTE: Firestore REST I/O is network wait, not Worker CPU; it does not');
console.log('count toward the 10 ms CPU limit. Confirm production numbers with:');
console.log('  npx wrangler tail --format json   → "cpuTime" (µs) per request.');
