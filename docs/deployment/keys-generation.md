# ES256 Key Pair Generation — Ticket Signing

> **Project:** POS Admin Panel
> **Algorithm:** ES256 (ECDSA over P-256 curve, SHA-256)
> **Format:** JWK (JSON Web Key)
> **Purpose:** Sign POS access tickets issued by the Cloudflare Worker

The Worker signs offline-capable tickets for the Android POS app. Tickets are verified by the POS app using the public key. The private key never leaves the Worker.

---

## Why ES256?

- ES256 provides strong security with small signatures (64 bytes).
- P-256 is widely supported on Android (via `java.security` / `KeyFactory`) and web (Web Crypto API).
- JWK format is compact and easy to inject as a Cloudflare secret.

---

## Option A: Generate with the Provided Script (Recommended)

Run `scripts/generate-keys.sh`. It uses OpenSSL to generate an ES256 key pair and outputs both keys in JWK format.

```bash
# From the repository root
bash scripts/generate-keys.sh
```

Output files:

| File | Contents | Use |
|---|---|---|
| `ticket-signing-private.jwk` | Private key JWK | Cloudflare secret `TICKET_SIGNING_PRIVATE_KEY_JWK` |
| `ticket-signing-public.jwk` | Public key JWK | Android POS app (ticket verification) |
| `ticket-signing-private.pem` | Private key PEM | Backup / archive only |
| `ticket-signing-public.pem` | Public key PEM | Backup / archive only |

> **Security:** Treat the private JWK like a password. Store it only in Cloudflare secrets and encrypted backups. Never commit it to git.

---

## Option B: Generate Manually with OpenSSL

### 1. Generate the private key (PEM)

```bash
openssl ecparam -name prime256v1 -genkey -noout -out ticket-signing-private.pem
```

### 2. Extract the public key (PEM)

```bash
openssl ec -in ticket-signing-private.pem -pubout -out ticket-signing-public.pem
```

### 3. Convert private key to JWK

The JWK for an EC private key looks like:

```json
{
  "kty": "EC",
  "crv": "P-256",
  "x": "<base64url-encoded x coordinate>",
  "y": "<base64url-encoded y coordinate>",
  "d": "<base64url-encoded private key>",
  "kid": "ticket-v1-20261201"
}
```

You can extract coordinates from the PEM using OpenSSL and convert to base64url. The provided script (`scripts/generate-keys.sh`) handles this automatically.

### 4. Convert public key to JWK

The JWK for an EC public key looks like:

```json
{
  "kty": "EC",
  "crv": "P-256",
  "x": "<base64url-encoded x coordinate>",
  "y": "<base64url-encoded y coordinate>",
  "kid": "ticket-v1-20261201"
}
```

---

## JWK Format Reference

### Private Key JWK (cloudflare secret)

```json
{
  "kty": "EC",
  "crv": "P-256",
  "x": "f83OJ3D2xF1Bg8vub9t21g",
  "y": "x_FEzRu9m36HLNNe_p6_tg",
  "d": "zMjdAH8F-R..."
}
```

### Public Key JWK (Android app)

```json
{
  "kty": "EC",
  "crv": "P-256",
  "x": "f83OJ3D2xF1Bg8vub9t21g",
  "y": "x_FEzRu9m36HLNNe_p6_tg"
}
```

> **Note:** The `d` field (private exponent) must never be shared outside Cloudflare.

---

## How the Worker Uses These Keys

1. The Worker imports `TICKET_SIGNING_PRIVATE_KEY_JWK` as a secret at runtime.
2. When a POS ticket is requested (`POST /pos/ticket`), the Worker:
   - Builds the ticket payload (business ID, plan, capabilities, limits, timestamps, nonce).
   - Signs it with ES256/SHA-256 using the private key.
   - Returns the signed ticket (JWT-like JSON with `signature` field).
3. The Android POS app verifies the ticket using the public key JWK embedded in the app.

---

## Key Rotation

See [runbooks/rotate-keys.md](../runbooks/rotate-keys.md) for the key rotation procedure.

- Rotate keys every 90 days or after any suspected compromise.
- Old keys must remain valid until all outstanding tickets expire (max 72 hours offline).
- Update `kid` in tickets to track which key signed each ticket.
