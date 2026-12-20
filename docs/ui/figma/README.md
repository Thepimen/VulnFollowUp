# VulnFollowUp — Prototipo Móvil de Alta Fidelidad (Figma)

> **Módulos:** Desarrollo de Interfaces (DI) · Programación Multimedia y Dispositivos Móviles (PMDM) · Sostenibilidad Aplicada  
> **Prototipo interactivo en Figma:** [Abrir diseño de VulnFollowUp en Figma](https://www.figma.com/design/cF3ZcVwcCMw283OEpzPa13/Sin-t%C3%ADtulo?node-id=0-1)  
> **Archivo editable local (`.fig`):** [`diseño.fig`](dise%C3%B1o.fig) (importable directamente en Figma desde *File → Import*)

---

## 1. Decisiones de diseño UX/UI

El prototipo interactivo móvil de **VulnFollowUp** consta de **9 pantallas** de alta fidelidad (formato `393 × 852 px`) orientadas a la gestión defensiva de vulnerabilidades y seguimiento de riesgo TIC bajo el Reglamento **DORA**:

- **Identidad visual y modo oscuro OLED:** consolidación de la marca **VulnFollowUp** en modo oscuro nativo (menor consumo energético en paneles OLED) con efecto *glassmorphism* e iluminación ambiental reservados exclusivamente a la pantalla de acceso para preservar la legibilidad en las vistas operativas.
- **Paleta cromática fría de severidades:** diferenciación clara entre *Crítica*, *Alta*, *Media* y *Baja* (en verde) combinando color, etiqueta textual y métricas numéricas (WCAG 2.1 nivel AA).
- **Navegación inferior unificada (4 destinos):** **Inicio**, **Informes**, **AI Assistant** y **Mensajes** (canal directo cliente–equipo vinculado a vulnerabilidades CVE), trasladando el acceso a **Ajustes** al avatar superior para evitar saturación en pantallas móviles.
- **Control de acceso basado en roles (RBAC):** tres variantes diferenciadas de la pantalla de **Ajustes** para los perfiles **Administrador**, **Analista** y **Lector**, reflejando sus permisos operativos reales sobre la plataforma.
- **Acceso biométrico (implementado en Android):** integrado en `01 · Acceso` y `Ajustes → Seguridad y biometría` mediante `androidx.biometric.BiometricPrompt` + `Android Keystore` (AES-256-GCM), con bóveda cifrada independiente de la sesión JWT activa.

---

## 2. Galería de pantallas

### 2.1. Acceso, inicio, informes y exportación

| 01 · Acceso | 02 · Inicio | 03 · Informes | 06 · Exportar informe |
| :---: | :---: | :---: | :---: |
| ![01 Acceso](screens/01-acceso.png) | ![02 Inicio](screens/02-inicio.png) | ![03 Informes](screens/03-informes.png) | ![06 Exportar informe](screens/06-exportar-informe.png) |

### 2.2. Asistente de mitigación (IA) y mensajería por CVE

| 04 · AI Assistant | 07 · Mensajes |
| :---: | :---: |
| ![04 AI Assistant](screens/04-ai-assistant.png) | ![07 Mensajes](screens/07-mensajes.png) |

### 2.3. Variantes de Ajustes según rol RBAC

| 05 · Ajustes (Administrador) | 08 · Ajustes (Analista) | 09 · Ajustes (Lector) |
| :---: | :---: | :---: |
| ![05 Ajustes Admin](screens/05-ajustes-admin.png) | ![08 Ajustes Analista](screens/08-ajustes-analista.png) | ![09 Ajustes Lector](screens/09-ajustes-lector.png) |

---

## 3. Inventario de recursos

| Archivo | Pantalla en Figma | Descripción |
| :--- | :--- | :--- |
| [`diseño.fig`](dise%C3%B1o.fig) | *Archivo completo* | Copia local editable del prototipo de 9 pantallas en formato nativo Figma (`.fig`). |
| [`screens/01-acceso.png`](screens/01-acceso.png) | `01 · Acceso` | Inicio de sesión *glassmorphism* con soporte para acceso biométrico. |
| [`screens/02-inicio.png`](screens/02-inicio.png) | `02 · Inicio` | Panel de KPIs, distribución de severidades en donut y actividad reciente. |
| [`screens/03-informes.png`](screens/03-informes.png) | `03 · Informes` | Listado filtrable de vulnerabilidades y acceso a exportación. |
| [`screens/04-ai-assistant.png`](screens/04-ai-assistant.png) | `04 · AI Assistant` | Asistente inteligente de mitigación defensiva (arquitectura *Amazon Bedrock*). |
| [`screens/05-ajustes-admin.png`](screens/05-ajustes-admin.png) | `05 · Ajustes` | Perfil y configuración completa para **Rol: Administrador**. |
| [`screens/06-exportar-informe.png`](screens/06-exportar-informe.png) | `06 · Exportar informe` | Selección de formato de exportación (**PDF** y **CSV**) con filtros activos. |
| [`screens/07-mensajes.png`](screens/07-mensajes.png) | `07 · Mensajes` | Mensajería directa cliente–equipo de ciberseguridad asociada a hallazgos CVE. |
| [`screens/08-ajustes-analista.png`](screens/08-ajustes-analista.png) | `08 · Ajustes · Analista` | Perfil y preferencias operativas para **Rol: Analista**. |
| [`screens/09-ajustes-lector.png`](screens/09-ajustes-lector.png) | `09 · Ajustes · Lector` | Perfil y vista de solo lectura para **Rol: Lector**. |
