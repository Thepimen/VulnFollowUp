#!/usr/bin/env bash
# Generates a self-signed PKCS12 TLS certificate for local development (localhost, 127.0.0.1 & Android Emulator 10.0.2.2)
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CERTS_DIR="${SCRIPT_DIR}/../certs"
KEYSTORE_PATH="${CERTS_DIR}/vulnfollowup-local.p12"

mkdir -p "${CERTS_DIR}"

if [[ -f "${KEYSTORE_PATH}" ]]; then
  echo "Keystore already exists at: ${KEYSTORE_PATH}"
  exit 0
fi

keytool -genkeypair \
  -alias vulnfollowup \
  -keyalg RSA \
  -keysize 2048 \
  -storetype PKCS12 \
  -keystore "${KEYSTORE_PATH}" \
  -storepass changeit \
  -validity 365 \
  -dname "CN=localhost, OU=DAM2, O=VulnFollowUp, L=Madrid, C=ES" \
  -ext "SAN=dns:localhost,ip:127.0.0.1,ip:10.0.2.2"

echo "Generated PKCS12 certificate at: ${KEYSTORE_PATH}"
