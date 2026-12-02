# Runbook: Rotate Ticket Signing Keys

> **Project:** POS Admin Panel
> **Trigger:** Scheduled key rotation (90 days), suspected key compromise, or key leakage
> **Owner:** SUPER_ADMIN or infrastructure lead
> **Estimated time:** 15 minutes

---

## 1. Trigger Conditions

- 90-day scheduled rotation
- Private key suspected compromised
- Private key accidentally committed or shared
- Employee offboarding who had access to the key

---

## 2. Prerequisites

- `scripts/generate-keys.sh` available
- Access to Cloudflare secrets (`wrangler secret put`)
- The Android POS app can be updated with a new public key (or supports multiple keys)

---

## 3. Key Rotation Strategy

The Worker signs tickets with a `kid` (key ID) field. The Android POS app verifies tickets using the public key. During rotation:

1. Generate a new key pair with a new `kid`.
2. Add the new private key as the Cloudflare secret.
3. The Worker starts signing with the new key.
4. Old tickets remain valid until they expire (max 72 hours offline).
5. The Android app must trust both old and new public keys during the transition.
6. After all old tickets expire, remove the old key.

> **Important:** Do NOT delete the old private key immediately. Tickets signed with the old key remain valid for up to 72 hours (offline expiry).

---

## 4. Procedure

### Step 1: Generate New Key Pair

```bash
# From the repository root
bash scripts/generate-keys.sh ./keys-new
```

This creates:
- `keys-new/ticket-signing-private.jwk` — new private key (for Cloudflare)
- `keys-new/ticket-signing-public.jwk` — new public key (for Android app)

### Step 2: Add New Private Key to Cloudflare

```bash
# From apps/api/
wrangler secret put TICKET_SIGNING_PRIVATE_KEY_JWK
# Paste the contents of keys-new/ticket-signing-private.jwk
```

> **Note:** This overwrites the existing secret. The Worker will immediately start using the new key for signing.

### Step 3: Deploy the Worker

```bash
./scripts/deploy.sh production
```

### Step 4: Distribute New Public Key to Android App

1. Provide `keys-new/ticket-signing-public.jwk` to the Android team.
2. The Android app should accept both the old and new public keys during the transition window.
3. Release the updated Android app.

### Step 5: Monitor

```bash
# Watch for verification failures
wrangler tail --env production
```

Look for ticket verification errors in the Android app or Worker logs.

### Step 6: Retire Old Key (After 72 Hours)

After 72 hours (maximum ticket offline validity), all tickets signed with the old key have expired:

1. Remove the old public key from the Android app (in the next app release).
2. Archive the old private key PEM/JWK to encrypted storage.
3. Delete the old key from active systems.

---

## 5. JWK Format Reference

The Cloudflare secret `TICKET_SIGNING_PRIVATE_KEY_JWK` should be a JSON object:

```json
{
  "kty": "EC",
  "crv": "P-256",
  "x": "<base64url>",
  "y": "<base64url>",
  "d": "<base64url-private-exponent>",
  "kid": "ticket-v1-20261201"
}
```

The public key JWK (for Android) omits the `d` field:

```json
{
  "kty": "EC",
  "crv": "P-256",
  "x": "<base64url>",
  "y": "<base64url>",
  "kid": "ticket-v1-20261201"
}
```

---

## 6. Verification

1. Request a new POS ticket via the Admin API:
   ```bash
   curl -X POST "https://pos-admin-api.<subdomain>.workers.dev/api/v1/pos/ticket" \
     -H "Authorization: Bearer <admin-token>"
   ```
2. Confirm the ticket's `kid` matches the new key ID.
3. Confirm the Android app can verify the new ticket.
4. Confirm old tickets (with previous `kid`) still verify during the transition.

---

## 7. Related Documents

- [keys-generation.md](../deployment/keys-generation.md) — Key generation details
- [last-admin-lockout.md](./last-admin-lockout.md] — Emergency access if lockout occurs during rotation
