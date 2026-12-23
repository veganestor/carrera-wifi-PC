# Carrera WiFi – Edición PC — Guía de Instalación, Actualización y Compilación (Windows 10 / 11 x64)

## 1. Requisitos para el usuario final

- **Sistema operativo:** Windows 10 (1809 o superior) o Windows 11 de **64 bits (x64)**.
- **Dependencias externas:** **Ninguna.** No necesitás instalar Java, JDK ni Gradle. El instalador incluye su propio runtime Java 21 optimizado y funciona **100% sin conexión (offline)**.
- **Controles soportados:** Teclado (con remapeo completo en Configuración), mouse en menús y joystick/gamepad USB opcional.

---

## 2. Cómo instalar Carrera WiFi – Edición PC

1. Descargá el instalador `CarreraWiFiPC-1.0.0-Setup-x64.exe` (generado desde GitHub Actions o compilado en Windows).
2. Hacé doble clic en el archivo `.exe`.
3. **Aviso sobre Windows SmartScreen (instalador sin firma digital):**
   Esta versión se distribuye **sin certificado comercial de firma digital (unsigned)**. Si Windows Defender SmartScreen muestra la pantalla *"Windows protegió su PC"*, hacé clic en **"Más información"** y luego en **"Ejecutar de todas formas"**.
4. Seguí el asistente en español:
   - Elegí la carpeta de instalación (por defecto `C:\Program Files\CarreraWiFiPC`).
   - Dejá marcada o desmarcá la opción de crear acceso directo en el **Escritorio**.
   - El instalador creará automáticamente el acceso directo en el **Menú Inicio** y el **Desinstalador oficial**.
5. Al finalizar, podés abrir el juego directamente desde el asistente, el Escritorio o el Menú Inicio.

---

## 3. Dónde se guardan tus partidas y cómo funcionan las actualizaciones

Todos tus datos personales se guardan **fuera de la carpeta de instalación**, en:

```text
%APPDATA%\CarreraWiFiPC\
```

Archivos conservados automáticamente:
- `save.json` — Monedas, récords, personajes, trajes, accesorios, mejoras y skins de vehículos, campañas, etapas, jefes, misiones y logros.
- `pc_settings.json` — Resolución (1920×1080 / 1366×768), pantalla completa/ventana, límite de FPS (30/60/120), calidad gráfica, escenario seleccionado, volumen maestro, controles personalizados y joystick.
- `pc_stats.json` — Estadísticas reales de partidas, distancia, monedas, preguntas respondidas y vehículos usados.
- `version_meta.json` — Historial de versiones instaladas y esquema de guardado.
- `backups\` — Copias automáticas previas a cualquier migración de esquema entre versiones.

### Cómo actualizar a una nueva versión (ej. 1.0.0 → 1.1.0)
1. Cerrá **Carrera WiFi – Edición PC** si está abierto.
2. Ejecutá el nuevo instalador `CarreraWiFiPC-1.1.0-Setup-x64.exe`.
3. Instalá normalmente (el instalador detecta el mismo `AppId` de actualización y reemplaza únicamente los binarios del programa).
4. Al abrir la nueva versión, el motor `PcSaveMigrationManager` detecta tu progreso anterior, crea un respaldo automático en `%APPDATA%\CarreraWiFiPC\backups\` si hubiera cambios de esquema y conserva **todo** tu avance.

### Cómo desinstalar
- Abrí **Configuración de Windows → Aplicaciones → Aplicaciones instaladas → Carrera WiFi – Edición PC → Desinstalar** (o desde el Menú Inicio).
- Por defecto, el desinstalador te preguntará si deseás **conservar tus partidas guardadas** (opción recomendada por defecto). Tus datos en `%APPDATA%\CarreraWiFiPC\` nunca se eliminan automáticamente sin tu confirmación explícita.

---

## 4. Cómo generar el instalador `.exe` en Windows

### Opción A — Automática en la nube (GitHub Actions `windows-latest`)
Este repositorio incluye el flujo listo para usar en:

```text
.github/workflows/pc-windows-release.yml
```

1. Subí o sincronizá el repositorio en GitHub.
2. Ingresá a la pestaña **Actions** → **Carrera WiFi PC - Compilacion e Instalador Windows x64**.
3. Pulsá **Run workflow** (podés ajustar la versión, el nombre del editor y el copyright antes de ejecutarlo).
4. Al terminar, descargá el artefacto `CarreraWiFiPC-Windows-x64-v1.0.0`, que contiene:
   - `CarreraWiFiPC-1.0.0-Setup-x64.exe` (instalador nativo completo de Windows)
   - `CarreraWiFiPC-1.0.0-Portable-x64.zip` (versión portable sin instalación)
   - `SHA256SUMS.txt` (sumas de verificación)
   - Todos los logs de pruebas, `jpackage`, Inno Setup y validación automática de instalación/actualización/desinstalación.

### Opción B — Local en tu PC Windows 10 / 11 (x64)
Requisitos en la PC de compilación:
- **JDK 21 (x64)** con `jpackage` en `PATH` (por ejemplo, Eclipse Temurin 21).
- **Gradle 9.3.1** (o `gradlew.bat`).
- **Inno Setup 6** instalado en su ruta predeterminada (`C:\Program Files (x86)\Inno Setup 6\ISCC.exe`).

Ejecutá en PowerShell desde la raíz del proyecto:

```powershell
.\pc-edition\packaging\windows\build-windows-installer.ps1
```

También podés personalizar versión, editor o copyright sin editar código:

```powershell
.\pc-edition\packaging\windows\build-windows-installer.ps1 -AppVersion "1.1.0" -AppPublisher "Nestor Vega" -AppCopyright "Copyright (c) 2026 Nestor Vega - Carrera WiFi"
```

Los archivos finales se guardarán en `pc-edition\build\windows-installer\`.

---

## 5. Personalizar metadatos comerciales

Editá el archivo `pc-edition/gradle.properties`:
- `pcAppCommercialName` — Nombre comercial mostrado al usuario.
- `pcAppVersion` — Versión del paquete (ej. `1.0.0`).
- `pcAppPublisher` — Nombre del editor/autor.
- `pcAppCopyright` — Aviso de derechos de autor.
- **Importante:** no cambies `pcAppUpgradeUuid` (`8E4B7C2A-9D31-4F62-B5C8-2D4E9A7F1034`) entre versiones para mantener la compatibilidad de actualizaciones en Windows.
