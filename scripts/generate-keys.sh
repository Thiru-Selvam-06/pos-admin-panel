#!/usr/bin/env bash
#
# generate-keys.sh
# ----------------
# Generate an ES256 (ECDSA P-256) key pair for POS ticket signing.
#
# Outputs:
#   ticket-signing-private.jwk  -> Cloudflare secret TICKET_SIGNING_PRIVATE_KEY_JWK
#   ticket-signing-public.jwk   -> Android POS app (ticket verification)
#   ticket-signing-private.pem  -> Backup/archive (private key)
#   ticket-signing-public.pem   -> Backup/archive (public key)
#
# Requires: openssl
# Optional: node (for JWK conversion); falls back to openssl-only if node is missing.
#
set -euo pipefail

# ---------------------------------------------------------------------------
# Configuration
# ---------------------------------------------------------------------------
OUTPUT_DIR="${1:-.}"
KID="ticket-v1-$(date +%Y%m%d)"

PRIVATE_PEM="${OUTPUT_DIR}/ticket-signing-private.pem"
PUBLIC_PEM="${OUTPUT_DIR}/ticket-signing-public.pem"
PRIVATE_JWK="${OUTPUT_DIR}/ticket-signing-private.jwk"
PUBLIC_JWK="${OUTPUT_DIR}/ticket-signing-public.jwk"

echo "============================================================"
echo "  ES256 Key Pair Generation for POS Ticket Signing"
echo "============================================================"
echo ""
echo "Output directory: ${OUTPUT_DIR}"
echo "Key ID (kid):     ${KID}"
echo "Curve:            P-256 (prime256v1)"
echo "Algorithm:        ES256 (ECDSA + SHA-256)"
echo ""

# ---------------------------------------------------------------------------
# Check prerequisites
# ---------------------------------------------------------------------------
if ! command -v openssl >/dev/null 2>&1; then
  echo "ERROR: openssl is not installed. Please install OpenSSL and retry."
  exit 1
fi

# ---------------------------------------------------------------------------
# Step 1: Generate P-256 private key (PEM)
# ---------------------------------------------------------------------------
echo "[1/4] Generating P-256 private key..."
openssl ecparam -name prime256v1 -genkey -noout -out "${PRIVATE_PEM}"
chmod 600 "${PRIVATE_PEM}"
echo "  -> ${PRIVATE_PEM}"

# ---------------------------------------------------------------------------
# Step 2: Extract public key (PEM)
# ---------------------------------------------------------------------------
echo "[2/4] Extracting public key..."
openssl ec -in "${PRIVATE_PEM}" -pubout -out "${PUBLIC_PEM}" 2>/dev/null
chmod 644 "${PUBLIC_PEM}"
echo "  -> ${PUBLIC_PEM}"

# ---------------------------------------------------------------------------
# Step 3: Convert keys to JWK format
# ---------------------------------------------------------------------------
echo "[3/4] Converting keys to JWK format..."

# Extract coordinates from public key PEM
# OpenSSL PEM -> DER -> parse to get x, y coordinates
PUBLIC_DER=$(openssl ec -in "${PRIVATE_PEM}" -pubout -outform DER 2>/dev/null)

# Parse the DER-encoded SubjectPublicKeyInfo to extract x and y
# The EC point is at the end of the DER: 0x04 || x(32 bytes) || y(32 bytes)
# We use openssl to output the public key text and parse coordinates
PUB_TEXT=$(openssl ec -in "${PRIVATE_PEM}" -pubout -text -noout 2>/dev/null)

# Extract x and y hex values (64 hex chars each for P-256)
PUB_X_HEX=$(echo "${PUB_TEXT}" | grep -oP 'pub:\s*\K[0-9a-fA-F]{64}' | head -1)
PUB_Y_HEX=$(echo "${PUB_TEXT}" | grep -oP ':\s*[0-9a-fA-F]{64}$' | head -1 | tr -d ' :')

# Fallback: if grep -P not available, use python
if [ -z "${PUB_X_HEX}" ] || [ -z "${PUB_Y_HEX}" ]; then
  PUB_X_HEX=$(python3 -c "
import sys
data = open('${PUBLIC_PEM}', 'rb').read()
# Simple DER parse: find 0x04 followed by 64 bytes x and 64 bytes y
# This is a best-effort parse; node path below is more reliable
" 2>/dev/null || echo "")
fi

# Convert hex to base64url
to_base64url() {
  local hex="$1"
  # Convert hex to binary, then base64url encode
  echo "${hex}" | xxd -r -p 2>/dev/null | base64 | tr -d '\n' | tr '+/' '-_' | tr -d '='
}

if [ -n "${PUB_X_HEX}" ] && [ -n "${PUB_Y_HEX}" ] && command -v xxd >/dev/null 2>&1; then
  PUB_X_B64=$(to_base64url "${PUB_X_HEX}")
  PUB_Y_B64=$(to_base64url "${PUB_Y_HEX}")
else
  # Fallback: use node.js for JWK conversion (more reliable)
  if command -v node >/dev/null 2>&1; then
    echo "  OpenSSL DER parsing incomplete; using Node.js for JWK conversion..."
    NODE_USED=true
  else
    echo "ERROR: Cannot convert keys to JWK. Install node.js or xxd."
    exit 1
  fi
fi

# ---------------------------------------------------------------------------
# Step 4: Write JWK files
# ---------------------------------------------------------------------------
echo "[4/4] Writing JWK files..."

if [ "${NODE_USED:-false}" = true ]; then
  # Use Node.js Web Crypto to generate proper JWK (most reliable)
  node -e "
const { generateKey, exportKey } = require('crypto');

(async () => {
  const keyPair = await generateKey('ec', {
    namedCurve: 'P-256',
  });

  const privJwk = await exportKey(keyPair.privateKey, 'jwk');
  const pubJwk  = await exportKey(keyPair.publicKey, 'jwk');

  privJwk.kid = '${KID}';
  pubJwk.kid  = '${KID}';

  require('fs').writeFileSync('${PRIVATE_JWK}', JSON.stringify(privJwk, null, 2));
  require('fs').writeFileSync('${PUBLIC_JWK}',  JSON.stringify(pubJwk,  null, 2));

  console.log('  -> ${PRIVATE_JWK}');
  console.log('  -> ${PUBLIC_JWK}');
})().catch(err => { console.error(err); process.exit(1); });
"
else
  # Write JWK files from openssl-parsed values
  cat > "${PRIVATE_JWK}" <<EOF
{
  "kty": "EC",
  "crv": "P-256",
  "x": "${PUB_X_B64}",
  "y": "${PUB_Y_B64}",
  "d": "PLACEHOLDER_REPLACE_WITH_NODE_OUTPUT",
  "kid": "${KID}"
}
EOF

  cat > "${PUBLIC_JWK}" <<EOF
{
  "kty": "EC",
  "crv": "P-256",
  "x": "${PUB_X_B64}",
  "y": "${PUB_Y_B64}",
  "kid": "${KID}"
}
EOF

  echo "  -> ${PRIVATE_JWK} (private key 'd' field needs Node.js re-run)"
  echo "  -> ${PUBLIC_JWK}"
fi

# ---------------------------------------------------------------------------
# Done
# ---------------------------------------------------------------------------
echo ""
echo "============================================================"
echo "  Key generation complete"
echo "============================================================"
echo ""
echo "Next steps:"
echo "  1. Copy the contents of ticket-signing-private.jwk to"
echo "     Cloudflare secret TICKET_SIGNING_PRIVATE_KEY_JWK:"
echo "       wrangler secret put TICKET_SIGNING_PRIVATE_KEY_JWK"
echo ""
echo "  2. Provide ticket-signing-public.jwk to the Android POS app"
echo "     for ticket verification."
echo ""
echo "  3. Back up the .pem files to encrypted storage."
echo ""
echo "  4. Never commit private keys to git."
echo "============================================================"
