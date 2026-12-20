# Especificación de Casos de Uso y Diagramas de Flujo — VulnFollowUp

> **Proyecto Intermodular 2.º DAM — Hito de Seguimiento (60–70 %)**  
> **Marco Normativo:** Reglamento (UE) 2022/2554 (DORA) · **Estándar Técnico:** FIRST CVSS Base v3.1 / v4.0  
> **Capa de Seguridad:** HTTPS/TLS (PKCS12) + Spring Security 6 Stateless + JWT RFC 7519 (`HS256`) + BCrypt (coste 12) + RBAC (`ADMIN`, `ANALYST`, `VIEWER`)

---

## Índice de Casos de Uso

| Código | Caso de Uso | Actores Autorizados | Endpoints REST |
| :---: | :--- | :--- | :--- |
| **CU-01** | Autenticación de usuario y emisión de JWT sobre HTTPS | `ADMIN`, `ANALYST`, `VIEWER` | `POST /api/auth/login` |
| **CU-02** | Consulta y registro de activos tecnológicos | Lectura: Todos · Alta: `ADMIN`, `ANALYST` | `GET /api/assets`, `POST /api/assets` |
| **CU-03** | Registro de vulnerabilidad con validación CVSS v3.1/v4.0 | `ADMIN`, `ANALYST` | `POST /api/vulnerabilities` |
| **CU-04** | Gestión del ciclo de vida, remediación y re-evaluación CVSS | `ANALYST` (hasta `RESUELTA`), `ADMIN` (incl. `CERRADA`) | `PATCH /api/vulnerabilities/{id}/status`, `POST /api/vulnerabilities/{id}/assessment` |
| **CU-05** | Consulta paginada, evidencias y panel DORA por proveedor | `ADMIN`, `ANALYST`, `VIEWER` | `GET /api/vulnerabilities`, `GET /api/vulnerabilities/{id}`, `GET /api/dashboard/summary`, `GET /api/providers/{id}/report` |
| **CU-06** | Importación masiva JSON transaccional con rollback ACID | `ADMIN`, `ANALYST` | `POST /api/vulnerabilities/import` |
| **CU-07** | Gestión de proveedores TIC (DORA Cap. V) y exportación PSP | Proveedores: `ADMIN` · Exportación: `ADMIN`, `ANALYST` | `POST/PUT /api/providers`, `GET /api/reports/export` |

---

## CU-01. Autenticación de Usuario y Emisión de Token JWT (HTTPS)

- **Actores:** Usuario registrado (`ADMIN`, `ANALYST` o `VIEWER`) desde cliente SPA Web/Escritorio, App Android o Postman.
- **Endpoint:** `POST /api/auth/login` (público en `SecurityConfig`, operado sobre HTTPS/SSL).
- **Precondiciones:**
  1. El servicio Spring Boot está en ejecución bajo HTTPS (`server.ssl.enabled=true`, puerto `8443`).
  2. La cuenta del usuario existe en la tabla `users` con `is_active = TRUE` y contraseña almacenada como hash `BCrypt` con sal aleatoria (coste 12).
- **Flujo Principal:**
  1. El cliente envía una petición `POST /api/auth/login` con cuerpo JSON (`username`, `password`).
  2. Jakarta Validation comprueba que ambos campos no estén en blanco (`@NotBlank`).
  3. `AuthService.login(...)` busca al usuario en `UserRepository`, verifica `is_active == true` y compara la contraseña en tiempo seguro mediante `BCryptPasswordEncoder.matches(...)`.
  4. `JwtTokenService` genera un token **JWT RFC 7519** firmado con `HMAC-SHA256` (`alg: "HS256"`) incluyendo los claims `sub`, `userId`, `role`, `iat` y `exp` (3600 s por defecto).
  5. El controlador devuelve `200 OK` con `LoginResponseDto` (`accessToken`, `tokenType: "Bearer"`, `expiresInSeconds` y resumen del usuario).
- **Flujos Alternativos y Manejo de Errores:**
  - **FA-1 (Campos faltantes o JSON malformado):** `GlobalExceptionHandler` responde `400 Bad Request` (`VALIDATION_ERROR`).
  - **FA-2 (Usuario inexistente, cuenta inactiva o contraseña errónea):** Para evitar enumeración de cuentas, el sistema responde siempre el mismo mensaje genérico `"Credenciales inválidas"` con `401 Unauthorized` (`UNAUTHORIZED`).
  - **FA-3 (Token manipulado, expirado o con `alg: "none"` en peticiones posteriores):** `JwtAuthenticationFilter` rechaza la petición y responde `401 Unauthorized` (`UNAUTHORIZED`).
- **Postcondiciones:** El cliente dispone de un token Bearer válido para invocar los endpoints protegidos según la matriz RBAC.

```mermaid
flowchart TD
    A(["Inicio: POST /api/auth/login (HTTPS)"]) --> B{"¿Payload JSON válido\n(username y password)?"}
    B -- No --> E400["400 Bad Request\nVALIDATION_ERROR"]
    B -- Sí --> C["Buscar usuario en tabla users"]
    C --> D{"¿Existe, is_active=true\ny BCrypt.matches == true?"}
    D -- No --> E401["401 Unauthorized\nUNAUTHORIZED\n(Credenciales inválidas)"]
    D -- Sí --> E["JwtTokenService firma token HS256\n(sub, userId, role, iat, exp)"]
    E --> OK["200 OK\nLoginResponseDto (Bearer JWT)"]
```

---

## CU-02. Gestión e Inventario de Activos Tecnológicos

- **Actores:** `ADMIN` / `ANALYST` (consulta y alta), `VIEWER` (solo consulta).
- **Endpoints:** `GET /api/assets` · `POST /api/assets`.
- **Precondiciones:**
  1. El usuario cuenta con un token JWT Bearer válido.
  2. Para dar de alta un activo (`POST`), el proveedor TIC referenciado (`providerId`) existe previamente en `ict_providers`.
- **Flujo Principal (Alta de Activo):**
  1. El cliente envía `POST /api/assets` con cabecera `Authorization: Bearer <token>` y DTO `AssetCreateRequestDto` (`assetCode`, `name`, `assetType`, `criticality`, `environment`, `ownerDepartment`, `ipAddress`, `operatingSystem`, `providerId`).
  2. `JwtAuthenticationFilter` valida el JWT y `SecurityConfig` comprueba que el rol sea `ADMIN` o `ANALYST`.
  3. Jakarta Validation verifica longitudes, campos obligatorios y el patrón `^[A-Z0-9-]+$` en `assetCode`.
  4. `AssetController` resuelve el proveedor TIC en `TicProviderRepository`.
  5. Se persiste la entidad `Asset` dentro de una transacción `@Transactional` vinculada 1:N a `ict_providers`.
  6. El backend responde `201 Created` con el `AssetDto` generado.
- **Flujo Principal (Consulta Paginada):**
  1. El usuario envía `GET /api/assets` con filtros opcionales (`providerId`, `criticality`, `environment`, `search`) y paginación estricta (`page >= 0`, `1 <= size <= 100`).
  2. El backend devuelve `200 OK` con `PaginatedResponseDto<AssetDto>`.
- **Flujos Alternativos y Manejo de Errores:**
  - **FA-1 (Sin token o token inválido):** `401 Unauthorized` (`UNAUTHORIZED`).
  - **FA-2 (Rol `VIEWER` intentando `POST /api/assets`):** `403 Forbidden` (`FORBIDDEN_ROLE`).
  - **FA-3 (`providerId` inexistente):** `404 Not Found` (`RESOURCE_NOT_FOUND`).
  - **FA-4 (Formato inválido o `size > 100`):** `400 Bad Request` (`VALIDATION_ERROR`).
  - **FA-5 (`assetCode` duplicado):** Restricción única en PostgreSQL traducida a conflicto.
- **Postcondiciones:** El activo queda disponible en la tabla `assets`, vinculado a su proveedor TIC DORA y listo para asociarse N:M a vulnerabilidades.

```mermaid
flowchart TD
    A(["Inicio: POST /api/assets"]) --> B{"¿JWT válido?"}
    B -- No --> E401["401 Unauthorized\nUNAUTHORIZED"]
    B -- Sí --> C{"¿Rol ADMIN o ANALYST?"}
    C -- No --> E403["403 Forbidden\nFORBIDDEN_ROLE"]
    C -- Sí --> D{"¿Validación DTO correcta\n(assetCode, criticality, providerId)?"}
    D -- No --> E400["400 Bad Request\nVALIDATION_ERROR"]
    D -- Sí --> E{"¿Existe providerId en ict_providers?"}
    E -- No --> E404["404 Not Found\nRESOURCE_NOT_FOUND"]
    E -- Sí --> F["Guardar entidad Asset (@Transactional)"]
    F --> OK["201 Created\nAssetDto"]
```

---

## CU-03. Registro de Vulnerabilidad con Validación CVSS Base (v3.1 / v4.0)

- **Actores:** `ADMIN`, `ANALYST`.
- **Endpoint:** `POST /api/vulnerabilities`.
- **Precondiciones:**
  1. Usuario autenticado con rol `ADMIN` o `ANALYST`.
  2. Al menos un activo existente en `assets` (`affectedAssetIds` no vacío).
- **Flujo Principal:**
  1. El cliente envía `POST /api/vulnerabilities` con `VulnerabilityCreateRequestDto` (`internalCode`, `cveId`, `title`, `description`, `cvssVersion`, `cvssVector`, `cvssScore`, `severity`, `remediationPlan`, `assignedTo`, `discoveredAt`, `targetRemediationDate`, `affectedAssetIds`).
  2. `SecurityConfig` verifica el rol (`ADMIN` o `ANALYST`).
  3. `VulnerabilityService.createVulnerability(...)` ejecuta todas las validaciones **antes del primer `INSERT`**:
     - Formato de `internalCode` (`^VFU-[0-9]{4,}$`) y `cveId` (`^CVE-[0-9]{4}-[0-9]{4,}$`) y unicidad.
     - Existencia de `assignedTo` (si viene informado) y de todos los IDs de `affectedAssetIds` (eliminando duplicados).
     - **Motor `CvssValidator.validate(...)`**:
       - Prefijo estricto (`"3.1"` exige `"CVSS:3.1/..."`; `"4.0"` exige `"CVSS:4.0/..."`).
       - Rango numérico `0.0 <= cvssScore <= 10.0` normalizado a 1 decimal.
       - Coherencia exacta entre nota y severidad (`0.0`=`NONE`, `0.1–3.9`=`LOW`, `4.0–6.9`=`MEDIUM`, `7.0–8.9`=`HIGH`, `9.0–10.0`=`CRITICAL`).
  4. Dentro de una única transacción `@Transactional`:
     - Inserta la vulnerabilidad en estado inicial `ABIERTA` y sus vínculos N:M en `vulnerability_assets`.
     - Inserta la valoración vigente (`is_current = TRUE`) en `cvss_assessments`.
     - Inserta el registro inmutable `VULNERABILITY_CREATED` en `audit_logs`.
  5. El controlador devuelve `201 Created` con `VulnerabilityDetailDto`.
- **Flujos Alternativos y Manejo de Errores:**
  - **FA-1 (Rol `VIEWER`):** `403 Forbidden` (`FORBIDDEN_ROLE`).
  - **FA-2 (Incoherencia CVSS, ej. versión `4.0` con vector `CVSS:3.1/...` o nota `9.8` con `LOW`):** `400 Bad Request` (`CVSS_COHERENCE_VIOLATION`).
  - **FA-3 (`internalCode` o `cveId` duplicado):** `409 Conflict` (`DUPLICATE_RESOURCE`).
  - **FA-4 (Algún activo o usuario asignado inexistente):** `400`/`404` sin efectuar ninguna inserción parcial.
- **Postcondiciones:** La vulnerabilidad queda persistida con integridad referencial 3NF, valoración CVSS coherente y traza inicial en `audit_logs`.

```mermaid
flowchart TD
    A(["Inicio: POST /api/vulnerabilities"]) --> B{"¿JWT válido y\nrol ADMIN/ANALYST?"}
    B -- No --> E40X["401 UNAUTHORIZED /\n403 FORBIDDEN_ROLE"]
    B -- Sí --> C{"¿Formatos VFU/CVE válidos\ny no duplicados?"}
    C -- Duplicado --> E409["409 Conflict\nDUPLICATE_RESOURCE"]
    C -- Formato inválido --> E400A["400 Bad Request\nVALIDATION_ERROR"]
    C -- Sí --> D{"¿Existen todos los\naffectedAssetIds?"}
    D -- No --> E404["400/404 Activos inexistentes"]
    D -- Sí --> E{"CvssValidator:\n¿Prefijo == Versión,\n0.0..10.0 y Nota == Severidad?"}
    E -- No --> E400B["400 Bad Request\nCVSS_COHERENCE_VIOLATION"]
    E -- Sí --> F["Transacción ACID:\n1. INSERT vulnerabilities (ABIERTA)\n2. INSERT vulnerability_assets (N:M)\n3. INSERT cvss_assessments (is_current=true)\n4. INSERT audit_logs"]
    F --> OK["201 Created\nVulnerabilityDetailDto"]
```

---

## CU-04. Gestión del Ciclo de Vida, Remediación y Re-evaluación CVSS

- **Actores:** `ANALYST` (transiciones hasta `RESUELTA`, reapertura y re-evaluación CVSS), `ADMIN` (todas las transiciones, incluido el cierre formal `CERRADA`).
- **Endpoints:** `PATCH /api/vulnerabilities/{id}/status` · `POST /api/vulnerabilities/{id}/assessment`.
- **Precondiciones:**
  1. Usuario autenticado con rol `ADMIN` o `ANALYST`.
  2. La vulnerabilidad `{id}` existe en la base de datos.
- **Flujo Principal (Cambio de Estado):**
  1. El cliente envía `PATCH /api/vulnerabilities/{id}/status` con `newStatus` y `justification` obligatoria (mínimo 10 caracteres).
  2. Si `newStatus == CERRADA`, `VulnerabilityController` verifica que el usuario tenga rol `ADMIN`.
  3. `VulnerabilityService.changeStatus(...)` valida la transición en la máquina de estados:
     - `ABIERTA` → `PENDIENTE DE REMEDIACIÓN`
     - `PENDIENTE DE REMEDIACIÓN` → `RESUELTA`
     - `RESUELTA` → `CERRADA` (solo `ADMIN`)
     - `RESUELTA` → `ABIERTA` (reapertura por regresión)
  4. Actualiza `status` (y `resolved_at` si pasa a `RESUELTA`/`CERRADA`, o `NULL` si reabre), aplicando bloqueo optimista (`@Version`) frente a ediciones simultáneas.
  5. Inserta una nueva fila inmutable en `audit_logs` con `previous_status`, `new_status`, `user_id`, `justification` y `timestamp`.
  6. Responde `200 OK` con `VulnerabilityDetailDto` actualizado.
- **Flujo Principal (Re-evaluación CVSS):**
  1. El analista envía `POST /api/vulnerabilities/{id}/assessment` con la nueva valoración CVSS v3.1/v4.0.
  2. `CvssValidator` valida la coherencia del nuevo vector, puntuación y severidad.
  3. En la misma transacción: marca `is_current = FALSE` en la valoración previa, inserta la nueva con `is_current = TRUE`, actualiza la instantánea CVSS en `vulnerabilities` y deja traza en `audit_logs`.
  4. Responde `201 Created` con `CvssAssessmentDto`.
- **Flujos Alternativos y Manejo de Errores:**
  - **FA-1 (`ANALYST` intenta pasar a `CERRADA`):** `403 Forbidden` (`FORBIDDEN_ROLE`).
  - **FA-2 (Salto ilegal de estado, ej. `ABIERTA` → `CERRADA`):** `409 Conflict` (`INVALID_STATE_TRANSITION`).
  - **FA-3 (Conflicto de concurrencia optimista `@Version`):** `409 Conflict` (`DUPLICATE_RESOURCE`).
  - **FA-4 (Vulnerabilidad inexistente):** `404 Not Found` (`RESOURCE_NOT_FOUND`).
  - **FA-5 (Re-evaluación CVSS incoherente):** `400 Bad Request` (`CVSS_COHERENCE_VIOLATION`).
- **Postcondiciones:** El cambio queda auditado de forma inmutable y recalcula de inmediato el riesgo DORA del proveedor TIC asociado (p. ej., `HostingSur S.L.` deja de estar `AT_RISK` cuando `VFU-0012` pasa a `RESUELTA`).

```mermaid
flowchart TD
    A(["Inicio: PATCH /api/vulnerabilities/{id}/status"]) --> B{"¿JWT válido y\nrol ADMIN/ANALYST?"}
    B -- No --> E40X["401 / 403"]
    B -- Sí --> C{"¿newStatus == CERRADA\ny rol != ADMIN?"}
    C -- Sí --> E403["403 Forbidden\nFORBIDDEN_ROLE\n(Solo ADMIN cierra)"]
    C -- No --> D{"¿Existe vulnerabilidad {id}?"}
    D -- No --> E404["404 Not Found\nRESOURCE_NOT_FOUND"]
    D -- Sí --> E{"¿Transición válida en\nmáquina de estados?"}
    E -- No --> E409A["409 Conflict\nINVALID_STATE_TRANSITION"]
    E -- Sí --> F{"¿Control optimista @Version\nsin conflicto?"}
    F -- Conflicto --> E409B["409 Conflict\nOptimistic Locking Failure"]
    F -- OK --> G["UPDATE vulnerabilities (status, resolved_at)\n+ INSERT audit_logs inmutable"]
    G --> OK["200 OK\nVulnerabilityDetailDto"]
```

---

## CU-05. Consulta Paginada de Evidencias y Evaluación DORA por Proveedor

- **Actores:** `VIEWER` (auditor externo / cliente financiero), `ANALYST`, `ADMIN`.
- **Endpoints:** `GET /api/vulnerabilities`, `GET /api/vulnerabilities/{id}`, `GET /api/dashboard/summary`, `GET /api/providers/{id}/report`.
- **Precondiciones:** Usuario autenticado con cualquier rol autorizado (`ADMIN`, `ANALYST` o `VIEWER`).
- **Flujo Principal:**
  1. El usuario consulta el listado filtrado mediante `GET /api/vulnerabilities` combinando filtros (`severity`, `status`, `assetId`, `providerId`, `assignedTo`, `minScore`, `maxScore`, `search`), ordenación (`sort`) y paginación estricta Green Software (`page >= 0`, `1 <= size <= 100`).
  2. Para inspeccionar evidencias completas, invoca `GET /api/vulnerabilities/{id}`, obteniendo vector CVSS, activos N:M, histórico de evaluaciones y `auditTrail`.
  3. Para supervisión ejecutiva DORA (Capítulo V), consulta `GET /api/dashboard/summary` y `GET /api/providers/{id}/report`, donde `ProviderRiskJdbcDao` ejecuta la agregación JDBC sobre `ict_providers -> assets -> vulnerability_assets -> vulnerabilities` y determina automáticamente `doraRiskStatus` (`AT_RISK` si existen vulnerabilidades `HIGH`/`CRITICAL` en `ABIERTA` o `PENDIENTE DE REMEDIACIÓN`, como `VFU-0012` en `HostingSur S.L.`).
  4. El backend responde `200 OK` con los DTOs proyectados.
- **Flujos Alternativos y Manejo de Errores:**
  - **FA-1 (`page < 0` o `size < 1` o `size > 100`):** `400 Bad Request` (`VALIDATION_ERROR`).
  - **FA-2 (`{id}` de vulnerabilidad o proveedor inexistente):** `404 Not Found` (`RESOURCE_NOT_FOUND`).
- **Postcondiciones:** Operación de solo lectura sin alteración del estado de la base de datos.

---

## CU-06. Importación Masiva JSON Transaccional con Rollback ACID

- **Actores:** `ADMIN`, `ANALYST`.
- **Endpoint:** `POST /api/vulnerabilities/import`.
- **Precondiciones:**
  1. Usuario autenticado con rol `ADMIN` o `ANALYST`.
  2. El cliente dispone de un array JSON de vulnerabilidades (p. ej., `data/vulnerabilities_seed.json` con 20 registros o `data/vulnerabilities_invalid_rollback_test.json` con el 4.º registro corrupto).
- **Flujo Principal:**
  1. El cliente envía el array JSON (directamente o envuelto en `{ "items": [...] }`) a `POST /api/vulnerabilities/import`.
  2. `SecurityConfig` verifica que el rol sea `ADMIN` o `ANALYST`.
  3. `VulnerabilityController` valida que el array no esté vacío y delega en `VulnerabilityService.importVulnerabilitiesFromJsonString(...)`, anotado con `@Transactional` (en paralelo, el motor PSP `PspConcurrencyAndProcessService` dispone de `ThreadPoolExecutor` acotado para pre-validación concurrente de lotes y protección de contadores de triaje mediante `ReentrantLock` y `AtomicInteger`).
  4. Dentro de una **única transacción ACID**, el servicio valida e inserta cada vulnerabilidad, sus vínculos N:M, su `CvssAssessment` y su `AuditLog`.
  5. Si todos los registros son válidos, ejecuta `COMMIT` y devuelve `200 OK` con `BatchImportResultDto` (`status: "COMMITTED"`, `insertedCount`, `rolledBack: false`, `executionTimeMs`).
- **Flujos Alternativos y Manejo de Errores:**
  - **FA-1 (Un registro del lote falla — p. ej. registro #4 `VFU-0094` con versión `4.0` y vector `CVSS:3.1/...`):** Se lanza `IllegalArgumentException`, Spring ejecuta **`ROLLBACK` completo de la transacción** (los registros válidos previos `#1`–`#3` no se persisten en PostgreSQL) y `GlobalExceptionHandler` responde `400 Bad Request` (`CVSS_COHERENCE_VIOLATION` o `VALIDATION_ERROR`) con detalle del error.
  - **FA-2 (Array vacío o JSON sintácticamente inválido):** `400 Bad Request` (`VALIDATION_ERROR`).
  - **FA-3 (Rol `VIEWER`):** `403 Forbidden` (`FORBIDDEN_ROLE`).
- **Postcondiciones:** O bien se persiste el 100 % del lote de forma atómica (`COMMIT`), o bien la base de datos queda exactamente en su estado previo (`ROLLBACK` total, cero corrupción parcial).

```mermaid
flowchart TD
    A(["Inicio: POST /api/vulnerabilities/import"]) --> B{"¿JWT válido y\nrol ADMIN/ANALYST?"}
    B -- No --> E40X["401 UNAUTHORIZED /\n403 FORBIDDEN_ROLE"]
    B -- Sí --> C{"¿Payload JSON es un\narray no vacío?"}
    C -- No --> E400A["400 Bad Request\nVALIDATION_ERROR"]
    C -- Sí --> D["BEGIN TRANSACTION (@Transactional)\nIterar registros 1..N"]
    D --> E{"Para registro i:\n¿Formato, unicidad, activos\ny CvssValidator OK?"}
    E -- "No (ej. registro #4 VFU-0094)" --> RB["ROLLBACK TOTAL ACID\n(Registros #1..#3 revertidos)"]
    RB --> E400B["400 Bad Request\nCVSS_COHERENCE_VIOLATION /\nVALIDATION_ERROR"]
    E -- Sí --> F["INSERT vulnerability + assets +\ncvss_assessment + audit_log"]
    F --> G{"¿Quedan registros\nen el lote?"}
    G -- Sí --> D
    G -- No --> CM["COMMIT TRANSACTION"]
    CM --> OK["200 OK\nBatchImportResultDto\n(COMMITTED, rolledBack=false)"]
```

---

## CU-07. Gestión de Proveedores TIC (DORA Cap. V) y Exportación PSP (`ProcessBuilder`)

- **Actores:**
  - Alta/edición de proveedores TIC (`POST /api/providers`, `PUT /api/providers/{id}`): exclusivamente `ADMIN`.
  - Exportación de informes ejecutivos (`GET /api/reports/export`): `ADMIN` y `ANALYST`.
- **Precondiciones:** Usuario autenticado con los permisos RBAC correspondientes.
- **Flujo Principal (Exportación mediante Subproceso del SO):**
  1. El usuario invoca `GET /api/reports/export?format=CSV|HTML` (con filtros opcionales `severity`, `status`, `providerId`).
  2. `ReportController` consulta las vulnerabilidades filtradas y llama a `PspConcurrencyAndProcessService.generateReportViaOsProcess(format, items)`.
  3. El servicio escribe los datos en un fichero temporal, lanza un **proceso hijo independiente de la JVM** mediante `ProcessBuilder` ejecutando `PspReportWorker` sin shell intermedia, captura `stdout`/`stderr`, controla timeout y valida `exitCode == 0`.
  4. Devuelve `200 OK` con `Content-Type: text/csv;charset=UTF-8` o `text/html;charset=UTF-8`.
- **Flujos Alternativos y Manejo de Errores:**
  - **FA-1 (`ANALYST` o `VIEWER` intentando `POST/PUT /api/providers`):** `403 Forbidden` (`FORBIDDEN_ROLE`).
  - **FA-2 (`VIEWER` intentando `GET /api/reports/export`):** `403 Forbidden` (`FORBIDDEN_ROLE`).
  - **FA-3 (Error o timeout en el subproceso `ProcessBuilder`):** Se registra el error de proceso en logs sin exponer secretos y se informa al cliente de forma controlada.
- **Postcondiciones:** El proveedor queda registrado/actualizado o el cliente recibe el informe `CSV`/`HTML` listo como evidencia de auditoría DORA.
