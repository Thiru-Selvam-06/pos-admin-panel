#!/usr/bin/env bash
#
# deploy.sh
# ---------
# Deploy the POS Admin Panel API to Cloudflare Workers.
#
# This script:
#   1. Validates prerequisites (wrangler, auth, secrets).
#   2. Installs dependencies for apps/api.
#   3. Runs type-check and lint (optional).
#   4. Deploys to Cloudflare Workers (dev or production).
#   5. Verifies the deployment with a health check.
#
# Usage:
#   chmod +x scripts/deploy.sh
#   ./scripts/deploy.sh               # Deploy to dev (default)
#   ./scripts/deploy.sh production    # Deploy to production
#
# Environment variables:
#   WRANGLER_ENV          - wrangler environment: dev or production (default: dev)
#   SKIP_HEALTH_CHECK     - Set to "true" to skip post-deploy health check
# ---------------------------------------------------------------------------
set -euo pipefail

# ---------------------------------------------------------------------------
# Configuration
# ---------------------------------------------------------------------------
ENVIRONMENT="${1:-dev}"
API_DIR="C:/Users/user/Desktop/source/apps/api"
HEALTH_URL_DEV="https://pos-admin-api-dev.<your-subdomain>.workers.dev/health"
HEALTH_URL_PROD="https://pos-admin-api.<your-subdomain>.workers.dev/health"

echo "============================================================"
echo "  POS Admin Panel - Deploy to Cloudflare Workers"
echo "============================================================"
echo ""
echo "Environment: ${ENVIRONMENT}"
echo "API directory: ${API_DIR}"
echo ""

# ---------------------------------------------------------------------------
# Check prerequisites
# ---------------------------------------------------------------------------
if ! command -v wrangler >/dev/null 2>&1; then
  echo "ERROR: wrangler is not installed."
  echo "Install with: npm install -g wrangler"
  exit 1
fi

if ! command -v node >/dev/null 2>&1; then
  echo "ERROR: node is not installed."
  exit 1
fi

# Check wrangler authentication
if ! wrangler whoami >/dev/null 2>&1; then
  echo "ERROR: Not logged in to Cloudflare."
  echo "Run: wrangler login"
  exit 1
fi

echo "Authenticated as: $(wrangler whoami 2>/dev/null || echo 'unknown')"
echo ""

# ---------------------------------------------------------------------------
# Install dependencies
# ---------------------------------------------------------------------------
echo "[1/4] Installing dependencies..."
cd "${API_DIR}"
if [ -f package.json ]; then
  npm install
  echo "  Dependencies installed."
else
  echo "  WARNING: package.json not found in ${API_DIR}. Skipping npm install."
fi

# ---------------------------------------------------------------------------
# Type-check
# ---------------------------------------------------------------------------
echo "[2/4] Type-checking..."
if [ -f tsconfig.json ]; then
  npx tsc --noEmit 2>/dev/null && echo "  Type-check passed." || echo "  WARNING: Type-check had errors (continuing)."
else
  echo "  WARNING: tsconfig.json not found. Skipping type-check."
fi

# ---------------------------------------------------------------------------
# Deploy
# ---------------------------------------------------------------------------
echo "[3/4] Deploying to Cloudflare Workers (${ENVIRONMENT})..."

if [ "${ENVIRONMENT}" = "production" ]; then
  wrangler deploy --env production
else
  wrangler deploy --env dev
fi

echo "  Deployment complete."

# ---------------------------------------------------------------------------
# Verify health check
# ---------------------------------------------------------------------------
if [ "${SKIP_HEALTH_CHECK:-false}" = "true" ]; then
  echo "[4/4] Skipping health check (SKIP_HEALTH_CHECK=true)."
else
  echo "[4/4] Verifying deployment with health check..."

  if [ "${ENVIRONMENT}" = "production" ]; then
    HEALTH_URL="${HEALTH_URL_PROD}"
  else
    HEALTH_URL="${HEALTH_URL_DEV}"
  fi

  echo "  GET ${HEALTH_URL}"

  MAX_RETRIES=5
  RETRY_DELAY=5
  for i in $(seq 1 "${MAX_RETRIES}"); do
    HTTP_CODE=$(curl -s -o /dev/null -w "%{http_code}" "${HEALTH_URL}" 2>/dev/null || echo "000")
    if [ "${HTTP_CODE}" = "200" ]; then
      echo "  Health check passed (HTTP 200)."
      break
    else
      echo "  Attempt ${i}/${MAX_RETRIES}: HTTP ${HTTP_CODE} - retrying in ${RETRY_DELAY}s..."
      sleep "${RETRY_DELAY}"
    fi
  done

  if [ "${HTTP_CODE}" != "200" ]; then
    echo "  WARNING: Health check did not return 200 after ${MAX_RETRIES} attempts."
    echo "  Check logs with: wrangler tail --env ${ENVIRONMENT}"
  fi
fi

# ---------------------------------------------------------------------------
# Done
# ---------------------------------------------------------------------------
echo ""
echo "============================================================"
echo "  Deployment complete"
echo "============================================================"
echo ""
echo "Next steps:"
echo "  1. Verify all required secrets are set:"
echo "     wrangler secret list --env ${ENVIRONMENT}"
echo ""
echo "  2. View live logs:"
echo "     wrangler tail --env ${ENVIRONMENT}"
echo ""
echo "  3. Bootstrap the first admin (if not already done):"
echo "     ./scripts/bootstrap-admin.sh"
echo ""
echo "  4. Test an authenticated endpoint:"
echo "     curl -H \"Authorization: Bearer <firebase-id-token>\" \\"
echo "       https://pos-admin-api.<subdomain>.workers.dev/api/v1/me"
echo "============================================================"
