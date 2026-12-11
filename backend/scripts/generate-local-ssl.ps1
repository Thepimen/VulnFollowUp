# Generates a self-signed PKCS12 TLS certificate for local development (localhost, 127.0.0.1 & Android Emulator 10.0.2.2)
$ErrorActionPreference = 'Stop'
$certsDir = Join-Path $PSScriptRoot '..\certs'
New-Item -ItemType Directory -Force -Path $certsDir | Out-Null
$keystorePath = Join-Path $certsDir 'vulnfollowup-local.p12'

if (Test-Path $keystorePath) {
    Write-Host "Keystore already exists at: $keystorePath"
    exit 0
}

keytool -genkeypair `
  -alias vulnfollowup `
  -keyalg RSA `
  -keysize 2048 `
  -storetype PKCS12 `
  -keystore $keystorePath `
  -storepass changeit `
  -validity 365 `
  -dname "CN=localhost, OU=DAM2, O=VulnFollowUp, L=Madrid, C=ES" `
  -ext "SAN=dns:localhost,ip:127.0.0.1,ip:10.0.2.2"

Write-Host "Generated PKCS12 certificate at: $keystorePath"
