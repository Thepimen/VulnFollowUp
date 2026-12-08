# VulnFollowUp

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![DORA Compliant](https://img.shields.io/badge/Compliance-EU_DORA_2022%2F2554-blue.svg)](https://eur-lex.europa.eu/eli/reg/2022/2554/oj)
[![Java: 21 LTS](https://img.shields.io/badge/Java-21_LTS-orange.svg)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot: 3.3.5](https://img.shields.io/badge/Spring_Boot-3.3.5_HTTPS-6DB33F.svg)](https://spring.io/projects/spring-boot)
[![React: 18 + TS](https://img.shields.io/badge/Desktop_SPA-React_18_%2B_TypeScript-00D3FB.svg)](https://react.dev/)
[![Android: Kotlin + Compose](https://img.shields.io/badge/Android-Kotlin_2.0_%2B_Room-83FD80.svg)](https://developer.android.com/jetpack/compose)
[![WCAG: 2.1_AA](https://img.shields.io/badge/Accessibility-WCAG_2.1_AA-green.svg)](https://www.w3.org/WAI/standards-guidelines/wcag/)

> **Defensive Vulnerability & ICT Third-Party Risk Management Platform aligned with the EU Digital Operational Resilience Act (DORA — Regulation (EU) 2022/2554) and FIRST CVSS Base v3.1 / v4.0.**

---

## 1. Project Overview & Regulatory Context

Under the European Union **Digital Operational Resilience Act (DORA)**, financial entities and critical **ICT** third-party service providers must establish continuous, auditable mechanisms to register, score, remediate, and track technical vulnerabilities across mission-critical assets and external supply-chain contracts.

**VulnFollowUp** is a defensive multi-platform engineering project (**2.º DAM Proyecto Intermodular**) built to unify technical vulnerability governance and third-party vendor risk in a single auditable system:

- **Dual CVSS Base v3.1 & v4.0 Validation**: Enforces strict vector prefix/syntax coherence, numeric range (`0.0–10.0`), and FIRST qualitative severity mapping across both database `CHECK` constraints and application services.
- **EU DORA Chapter V Supply-Chain Governance**: Connects vulnerabilities (`N:M`) to technological assets and their managing ICT vendors (`1:N`), automatically flagging providers with active `HIGH`/`CRITICAL` flaws as `AT_RISK` ahead of contract review deadlines (`HostingSur S.L. / VFU-0012` reference scenario).
- **Audited Lifecycle & PSP Concurrency**: Enforces a 4-state remediation workflow (`ABIERTA -> PENDIENTE DE REMEDIACIÓN -> RESUELTA -> CERRADA`) backed by append-only `audit_logs`, multi-threaded batch processing (`ThreadPoolExecutor` + `ReentrantLock` / `AtomicInteger`), and external OS report generation (`ProcessBuilder`).

### Development Team
- **Noelia Cantador Bosqued (`NoeCB`)** — Spring Boot Backend Core (`backend/`), Spring Security JWT/BCrypt, JPA/Hibernate & JDBC Persistence, Database Schema/Seed Design, Secret Externalization & Figma Mobile UI/UX Prototype (`docs/ui/figma/`).
- **Luis Lázaro Pimentel (`Thepimen`)** — System Architecture & Gitflow, Desktop/Web SPA (`desktop-client/`), Android Offline-First Client (`android-app/`), OpenAPI 3.1 Contract, CVSS/PSP Concurrency & Process Engine, Postman Unified Suite & Transversal Modules.

### Verified Technical Stack

| Tier | Technology & Verified Version | Key Modules & Purpose |
|---|---|---|
| **Backend API** | **Java 21 LTS** · **Spring Boot `3.3.5`** · Maven `3.9+` | Spring Web (HTTPS/TLS 1.3), Spring Security (BCrypt cost 12 + RFC 7519 HS256 JWT), Spring Data JPA (Hibernate `6.5.3`), Validation, JDBC DAO, `ExecutorService` & `ProcessBuilder` |
| **Database** | **PostgreSQL `15+`** (`org.postgresql:postgresql`) | 3NF relational schema, CVSS v3.1/v4.0 `CHECK` constraints, append-only `audit_logs` triggers, composite pagination indexes |
| **Desktop / Web SPA** | **React `18.3`** · **TypeScript `5.6`** · **Vite `5.4`** | GSAP `3.14` (`ScrollTrigger`), WCAG 2.1 AA dark/light token system, 3D Landing, Executive DORA Dashboard, Slide-Over Inspector & Offline Demo Store |
| **Android Client** | **Kotlin `2.0.21`** · **AGP `8.7.3`** · Gradle `8.9` (`minSdk 26`, `targetSdk 35`) | Jetpack Compose (Material 3 BOM `2024.10.01`), Room `2.6.1` (KSP SQLite offline cache), Retrofit `2.11` / OkHttp `4.12`, Jetpack DataStore |
| **QA & Testing** | **JUnit 5** · **Testcontainers** (`postgres:16-alpine`) · **Postman** | 31 fast unit/security/controller/PSP concurrency tests + PostgreSQL 16 Testcontainers integration suite + 33-request Postman HTTPS suite |

---

## 2. Architecture & Repository Structure

```text
VulnFollowUp/
├── backend/                 # Java 21 + Spring Boot 3.3.5 REST API over HTTPS (PSP, AD, SGE)
│   ├── scripts/             # Helper scripts to generate local PKCS12 TLS certificate (keytool)
│   ├── src/main/            # Controllers, Services, Security (JWT/RBAC), JPA Entities & JDBC DAO
│   ├── src/test/            # JUnit 5, MockMvc RBAC, PSP race-condition & Testcontainers suites
│   └── tests/               # Exported Postman collection & environment (.json)
├── database/                # PostgreSQL 3NF DDL & synthetic seed scripts
│   ├── schema/01_schema.sql # Canonical tables, CHECK constraints, indexes & audit triggers
│   ├── seed/02_seed_data.sql# 4 RBAC users, 5 DORA ICT providers, 8 assets & 20 synthetic CVEs
│   └── er-diagram.md        # Entity-Relationship model (Mermaid diagram & schema reference)
├── data/                    # JSON datasets (20 valid CVEs + atomic rollback test batch VFU-0091..0094)
├── desktop-client/          # React 18 + TypeScript + Vite SPA (WCAG 2.1 AA, 3D Landing & DORA Console)
├── android-app/             # Native Android Kotlin + Jetpack Compose + Room offline-first client
├── docs/                    # OpenAPI 3.1, UI/UX wireframes, SGE BPMN, IPE II, English & Sustainability
├── .env.example             # Root/Backend environment variables template (DB, JWT, SSL, CORS)
└── README.md                # Technical setup & reproducibility guide
```

```mermaid
flowchart LR
    subgraph Clients["Client Tier (WCAG 2.1 AA)"]
        SPA["Desktop / Web SPA\n(React 18 + TypeScript)"]
        AND["Android Mobile App\n(Kotlin + Compose + Room Cache)"]
    end

    subgraph Server["Core Platform (HTTPS / TLS 1.3)"]
        API["Spring Boot 3.3.5 REST API\n(JWT RBAC · ExecutorService · ProcessBuilder)"]
        DB[("PostgreSQL 15+ (3NF)\nUsers · Providers · Assets · Vulns · AuditLogs")]
    end

    SPA -->|"HTTPS JSON (:8443)"| API
    AND -->|"HTTPS JSON & Offline Sync (:8443)"| API
    API -->|"HikariCP (JPA + JDBC)"| DB
```

---

## 3. Prerequisites & Environment Configuration

### Required Tools
- **JDK 21 LTS** (includes `keytool` in `bin/`)
- **Apache Maven `3.9+`**
- **PostgreSQL `15+`** (local service or Docker container on port `5432`)
- **Node.js `18 LTS+`** & `npm` (for `desktop-client/`)
- **Android Studio Ladybug (`2024.2.1+`)** with **Android SDK 35** (for `android-app/`)

### Environment Files Setup (Mandatory Before Boot)
No real credentials, JWT secrets, or TLS keystores are committed to Git, and `backend/src/main/resources/application.properties` deliberately omits hardcoded secret fallbacks (`DB_PASSWORD`, `SSL_KEYSTORE_PASSWORD`, `JWT_SECRET`). You **must** copy the provided templates into `.env` before starting Docker Compose or Spring Boot:

```bash
# 1. Root / Backend environment template (auto-imported by Docker Compose & Spring Boot)
cp .env.example .env

# 2. Desktop SPA environment template
cp desktop-client/.env.example desktop-client/.env.local

# 3. Android SDK & API URL template
cp android-app/local.properties.example android-app/local.properties
```

Key backend variables defined in [`.env.example`](.env.example):
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (`POSTGRES_PASSWORD`) — PostgreSQL JDBC connection (**required**).
- `JWT_SECRET` (minimum 32 UTF-8 bytes for `HS256`, **required**), `JWT_EXPIRATION_SECONDS`.
- `SERVER_PORT=8443`, `SSL_ENABLED=true`, `SSL_KEYSTORE_PATH=file:./certs/vulnfollowup-local.p12`, `SSL_KEYSTORE_PASSWORD` (**required** when `SSL_ENABLED=true`), `SSL_KEY_ALIAS=vulnfollowup`.
- `CORS_ALLOWED_ORIGINS` — Comma-separated allowed frontend origins (`localhost` and `127.0.0.1`).

---

## 4. Database Setup (Reproducible SQL)

### Option A — 1-Command Docker Compose (Recommended)
[`docker-compose.yml`](docker-compose.yml) provisions **PostgreSQL 16** and automatically executes [`01_schema.sql`](database/schema/01_schema.sql) and [`02_seed_data.sql`](database/seed/02_seed_data.sql) on first boot (reading credentials and `POSTGRES_HOST_PORT` from `.env`):

```bash
docker compose up -d
```
*(Tip: if port `5432` is already occupied on your machine by another container, set `POSTGRES_HOST_PORT=5433` and `DB_URL=jdbc:postgresql://localhost:5433/vulnfollowup` in `.env` before running `docker compose up -d`; Spring Boot imports `.env` automatically).*

### Option B — Native PostgreSQL (`psql`)
Create the `vulnfollowup` PostgreSQL database and execute the schema and seed scripts in strict order:

```bash
# 1. Create database (if it does not exist yet)
psql -U postgres -c "CREATE DATABASE vulnfollowup;"

# 2. Create 3NF tables, CVSS v3.1/v4.0 CHECK constraints, triggers and indexes
psql -U postgres -d vulnfollowup -f database/schema/01_schema.sql

# 3. Load synthetic seed (4 users, 5 DORA providers, 8 assets, 20 CVEs including VFU-0012)
psql -U postgres -d vulnfollowup -f database/seed/02_seed_data.sql
```

---

## 5. Local HTTPS / SSL Certificate Generation (`keytool`)

Spring Boot serves the REST API over **HTTPS on port `8443`** using a local `PKCS12` keystore (`backend/certs/vulnfollowup-local.p12`). Both `*.p12` and `backend/certs/` are git-ignored so private keys never leave your machine.

Generate the self-signed certificate including Subject Alternative Names (`SAN`) for `localhost`, `127.0.0.1`, and the Android Emulator host loopback (`10.0.2.2`):

### Option A — Windows (PowerShell)
```powershell
New-Item -ItemType Directory -Force -Path backend\certs | Out-Null
keytool -genkeypair `
  -alias vulnfollowup `
  -keyalg RSA `
  -keysize 2048 `
  -storetype PKCS12 `
  -keystore backend\certs\vulnfollowup-local.p12 `
  -storepass changeit `
  -validity 365 `
  -dname "CN=localhost, OU=DAM2, O=VulnFollowUp, L=Madrid, C=ES" `
  -ext "SAN=dns:localhost,ip:127.0.0.1,ip:10.0.2.2"
```
*(Or simply run `.\backend\scripts\generate-local-ssl.ps1`)*

### Option B — Linux / macOS (Bash)
```bash
mkdir -p backend/certs
keytool -genkeypair \
  -alias vulnfollowup \
  -keyalg RSA \
  -keysize 2048 \
  -storetype PKCS12 \
  -keystore backend/certs/vulnfollowup-local.p12 \
  -storepass changeit \
  -validity 365 \
  -dname "CN=localhost, OU=DAM2, O=VulnFollowUp, L=Madrid, C=ES" \
  -ext "SAN=dns:localhost,ip:127.0.0.1,ip:10.0.2.2"
```
*(Or simply run `./backend/scripts/generate-local-ssl.sh`)*

---

## 6. Running the Stack (Step-by-Step)

### 6.1 Start the Spring Boot Backend (`https://localhost:8443`)
```bash
cd backend
mvn clean spring-boot:run
```
Verify the HTTPS health endpoint (`-k` skips self-signed CA verification in `curl`):
```bash
curl -k https://localhost:8443/api/health
# Expected: {"service":"vulnfollowup-backend","status":"UP"}
```

### 6.2 Start the Desktop / Web SPA (`desktop-client/`)
```bash
cd desktop-client
npm install
npm run dev
```
- Open `http://localhost:5173` (3D Landing) or `http://localhost:5173/dashboard` (DORA Console).
- To connect live against `https://localhost:8443` with a self-signed certificate, visit `https://localhost:8443/api/health` once in your browser and accept the local certificate warning, then sign in at `/login`. If the backend is not running, the SPA operates seamlessly in **Interactive Offline Demo Mode**.

### 6.3 Build & Run the Android App (`android-app/`)
1. Ensure `android-app/local.properties` defines your SDK path and backend HTTPS URL:
   - **Android Emulator**: `vulnfollowup.api.baseUrl=https://10.0.2.2:8443/`
   - **Physical Device (same Wi-Fi/LAN)**: `vulnfollowup.api.baseUrl=https://<YOUR_PC_LAN_IP>:8443/`
2. Build the debug APK from terminal or run directly from Android Studio:
   ```bash
   cd android-app
   ./gradlew assembleDebug
   ```
   *(In `DEBUG` builds, `NetworkModule` accepts the local self-signed certificate for `10.0.2.2` / `localhost`; `release` builds enforce strict system CA verification.)*

---

## 7. Test Accounts & RBAC Matrix

The SQL seed (`database/seed/02_seed_data.sql`) provisions 4 synthetic accounts hashed with **BCrypt (cost 12)**:

| Username | Demo Password | Role | Key Permissions |
|---|---|---|---|
| `admin_dora` | `AdminDora#2026!` | **`ADMIN`** | Full access: onboard/edit DORA ICT providers, transition vulnerabilities to `CERRADA`, delete records, batch import & report export. |
| `analyst_soc` | `AnalystSoc#2026!` | **`ANALYST`** | Register IT assets & CVEs, run atomic JSON imports, add CVSS v3.1/v4.0 assessments, transition states up to `RESUELTA` & export CSV/HTML reports. |
| `analyst_appsec` | `AnalystApp#2026!` | **`ANALYST`** | Same operational SOC/AppSec permissions as `analyst_soc` (cannot modify ICT providers or close to `CERRADA` -> `403 Forbidden`). |
| `auditor_viewer` | `ViewerDora#2026!` | **`VIEWER`** | Read-only audit access to dashboards, vulnerabilities, assets, and DORA compliance reports (all write endpoints return `403 Forbidden`). |

---

## 8. Core REST Endpoints, Testing & Postman Verification

### Core API Surface

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/health` | Public | Backend liveness check (`UP`). |
| `POST` | `/api/auth/login` | Public | Verify BCrypt credentials and issue HS256 Bearer JWT. |
| `GET` | `/api/dashboard/summary` | All roles | Aggregated DORA & CVSS KPIs and `AT_RISK` ICT vendors. |
| `GET` / `POST` | `/api/assets` | Read: All / Write: `ADMIN`, `ANALYST` | Paginated IT asset inventory and asset registration. |
| `GET` / `POST` | `/api/vulnerabilities` | Read: All / Write: `ADMIN`, `ANALYST` | Paginated CVE query and validated CVSS v3.1/v4.0 creation. |
| `GET` / `DELETE` | `/api/vulnerabilities/{id}` | Read: All / Delete: `ADMIN` | Full vulnerability detail (`audit_logs`, N:M assets) or deletion. |
| `PATCH` | `/api/vulnerabilities/{id}/status` | `ADMIN`, `ANALYST` (`CERRADA`: `ADMIN`) | Audited lifecycle transition with mandatory justification. |
| `POST` | `/api/vulnerabilities/{id}/assessment` | `ADMIN`, `ANALYST` | Append a new validated CVSS v3.1/v4.0 score & vector. |
| `POST` | `/api/vulnerabilities/import` | `ADMIN`, `ANALYST` | Transactional JSON batch import with full rollback on invalid rows. |
| `GET` / `POST` / `PUT` | `/api/providers` | Read: All / Write: `ADMIN` | EU DORA Chapter V ICT third-party provider registry. |
| `GET` | `/api/providers/{id}/report` | All roles | DORA vendor risk report, managed assets & active breaches. |
| `GET` | `/api/reports/export` | `ADMIN`, `ANALYST` | Generate `CSV` or `HTML` executive report via OS `ProcessBuilder`. |

### Automated Backend Tests (JUnit 5 & Testcontainers)
SSL is automatically disabled in the `test` profile (`server.ssl.enabled=false`) so the unit, security, controller and PSP concurrency suite runs reproducibly **without requiring Docker or a local `.p12` keystore**:
```bash
cd backend
mvn test
```
When **Docker Desktop** is running, execute the full PostgreSQL 16 integration suite (`PostgresBackendIntegrationTest` and `HttpApiPostgresIntegrationTest` with `open-in-view=false`) via the `integration` Maven profile:
```bash
cd backend
mvn verify -Pintegration
```

### Postman Collection (`backend/tests/`)
1. Open **Postman** and import the canonical unified suite [`backend/tests/vulnfollowup.postman_collection.json`](backend/tests/vulnfollowup.postman_collection.json) (**5 folders · 33 automated requests**) together with [`backend/tests/vulnfollowup.postman_environment.json`](backend/tests/vulnfollowup.postman_environment.json).
2. In **Postman -> Settings -> General**, turn **OFF** *"SSL certificate verification"* so Postman accepts the local `keytool` self-signed certificate on `https://localhost:8443`.
3. Select the **VulnFollowUp — Local HTTPS (8443)** environment and run the collection to verify HTTPS security headers, login across all 3 RBAC roles, negative RBAC (`401`/`403`), SQL pagination & provider search, CVSS v3.1/v4.0 syntax/coherence validation (`400`), illegal state transition (`409`), `remediation_comments` + `audit_logs`, 20-item concurrent `ExecutorService` batch import, atomic `VFU-0094` rollback (`ROLLED_BACK_ON_ERROR`), `HostingSur S.L.` DORA risk report (`isCriticalThirdParty`), and `ProcessBuilder` CSV/HTML exports.

---

## 9. UI/UX Design & Prototypes

- **High-Fidelity Mobile Prototype (9 Screens · `393 × 852 px` · OLED Dark Mode & RBAC Views)**:
  - **Interactive Figma Design:** [Open VulnFollowUp Prototype in Figma](https://www.figma.com/design/cF3ZcVwcCMw283OEpzPa13/Sin-t%C3%ADtulo?node-id=0-1)
  - **Editable Local Backup (`.fig`):** [`docs/ui/figma/diseño.fig`](docs/ui/figma/dise%C3%B1o.fig) (import directly via *Figma -> File -> Import*)
  - **Screen Gallery & UX/UI Decisions:** [`docs/ui/figma/README.md`](docs/ui/figma/README.md) (9 static PNG captures in `docs/ui/figma/screens/`)
- **Wireframes, Navigation Flows & WCAG 2.1 AA Contrast Audit**: [`docs/ui/wireframes-and-accessibility.md`](docs/ui/wireframes-and-accessibility.md).

---

## 10. License

Released under the [MIT License](https://opensource.org/licenses/MIT) for academic and defensive cybersecurity engineering purposes (**2.º DAM**).
