# VulnFollowUp — Android Mobile Client (`android-app/`)

Offline-first native Android application built with **Kotlin 2.0**, **Jetpack Compose (Material 3)**, **Room (SQLite)**, **Retrofit 2 / OkHttp 4**, and **Jetpack DataStore** for field incident analysts operating under the **EU DORA Regulation (2022/2554)**.

---

## 1. Architecture & Technical Stack

- **Language & SDK**: Kotlin `2.0.21` (JVM 17), `minSdk = 26` (Android 8.0), `compileSdk = 35`, `targetSdk = 35`.
- **UI & Accessibility (WCAG 2.1 AA)**: Faithful 9-screen Jetpack Compose port of the Figma OLED dark prototype (`01 · Acceso`, `02 · Inicio`, `03 · Informes`, `04 · AI Assistant`, `05/08/09 · Ajustes` per RBAC role, `06 · Exportar informe` PDF/CSV bottom sheet, and `07 · Mensajes`), with `>= 48dp` interactive touch targets and accessible `SeverityBadge` / `StatusBadge` TalkBack semantics.
- **Native Biometric Authentication (`BiometricPrompt` + `AndroidKeyStore`)**:
  - `BiometricAuthManager` (`androidx.biometric:biometric:1.1.0`) supports both Class 3 `BIOMETRIC_STRONG` (`CryptoObject` with hardware-bound AES-256-GCM key invalidated on biometric re-enrollment) and Class 2 `BIOMETRIC_WEAK` (Face Unlock) seamlessly.
  - Encrypted session storage lives in a dedicated DataStore (`vulnfollowup_biometric_vault`) separate from the active JWT session (`vulnfollowup_secure_session`), so logging out preserves 1-tap biometric unlock on `01 · Acceso` while disabling biometrics in `Ajustes → Seguridad y biometría` wipes the vault and deletes the Keystore key.
- **Amazon Bedrock Defensive AI Proxy (`04 · AI Assistant`)**:
  - Connects to the Spring Boot endpoint `POST /api/ai/chat` (backed by AWS SDK for Java v2 `bedrockruntime` Converse API with live PostgreSQL CVSS + DORA context) so **no AWS credentials are ever embedded in the APK**.
  - Falls back automatically to the local offline Room defensive assistant when the backend is unreachable.
  - Configure `AWS_REGION`, `BEDROCK_MODEL_ID`, and either `AWS_BEARER_TOKEN_BEDROCK` or `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` / `AWS_SESSION_TOKEN` in root `.env`.
- **Networking & JWT Security**:
  - `VulnFollowUpApi` (Retrofit 2 + Gson) bound 1:1 to the Spring Boot REST contracts (`/api/auth/login`, `/api/vulnerabilities`, `/api/vulnerabilities/{id}`, `/api/vulnerabilities/{id}/status`).
  - `AuthInterceptor` injects `Authorization: Bearer <token>` on authenticated endpoints and automatically clears expired sessions on `401 Unauthorized`.
  - **Local Development HTTPS Support**: `network_security_config.xml` forbids cleartext HTTP globally (`cleartextTrafficPermitted="false"`). In `BuildConfig.DEBUG` builds only, `NetworkModule` accepts the local self-signed `PKCS12` certificate generated via `keytool` (`SAN=dns:localhost,ip:127.0.0.1,ip:10.0.2.2`), whereas `release` builds enforce strict system CA and hostname verification.
- **Offline-First Persistence (`Room` + `DataStore`)**:
  - `VulnRepository` implements a *network-first with SQLite Room cache fallback* strategy: synced vulnerabilities are persisted in `cached_vulnerabilities`, and if the backend or network is unreachable, cached records are served seamlessly with an explicit **Offline Cache Mode** banner.
  - Role-aware lifecycle transitions (`ABIERTA -> PENDIENTE DE REMEDIACIÓN -> RESUELTA -> CERRADA`) enforce RBAC directly in `VulnerabilityDetailScreen` (`VIEWER` read-only; `CERRADA` restricted to `ADMIN`).

---

## 2. Prerequisites

- **Android Studio Ladybug (2024.2.1+)** or newer
- **Android SDK Platform 35** (`platforms;android-35`) & Build-Tools `35.0.0+`
- **JDK 17 or JDK 21 LTS**
- Running **VulnFollowUp Spring Boot Backend** over HTTPS (`https://localhost:8443`) with its local `.p12` certificate generated (see root `README.md`)

---

## 3. Configuring Backend URL (`local.properties`)

1. Copy `local.properties.example` to `local.properties` inside `android-app/` (`local.properties` is git-ignored):
   ```bash
   cp local.properties.example local.properties
   ```
2. Set `sdk.dir` (configured automatically when opened in Android Studio) and `vulnfollowup.api.baseUrl`:
   - **Android Emulator** (maps host `localhost` to `10.0.2.2`):
     ```properties
     vulnfollowup.api.baseUrl=https://10.0.2.2:8443/
     ```
   - **Physical Android Device** on the same Wi-Fi/LAN (replace with your computer's LAN IP and include that IP in the `keytool` SAN if needed):
     ```properties
     vulnfollowup.api.baseUrl=https://192.168.1.50:8443/
     ```

---

## 4. Building & Running

### From Terminal (Gradle Wrapper)
```bash
cd android-app
./gradlew assembleDebug
```
*(On Windows PowerShell: `.\gradlew.bat assembleDebug`)*

### From Android Studio
1. Open the **`android-app`** directory as an existing project in Android Studio.
2. Let Gradle sync complete (`libs.versions.toml` + KSP Room code generation).
3. Start an Android Virtual Device (API 26–35) and click **Run `app`**.
4. Log in with any of the seeded RBAC accounts (`admin_dora` / `AdminDora#2026!`, `analyst_soc` / `AnalystSoc#2026!`, `auditor_viewer` / `ViewerDora#2026!`).
