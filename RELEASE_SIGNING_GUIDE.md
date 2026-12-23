# Guía de Firma Release Segura — Carrera WiFi

Esta guía explica cómo generar, resguardar y utilizar una clave propia de distribución **Release** para **Carrera WiFi** (`com.aistudio.carrerawifi.fmgjln`) sin modificar la firma **Debug** (`debug.keystore`) ni guardar contraseñas en el repositorio.

---

## 1. Separación de claves Debug vs. Release

- **Debug (`signingConfigs.debugConfig`):** usa `${rootDir}/debug.keystore` (alias `androiddebugkey`). No modificar `debug.keystore` ni `debug.keystore.base64`.
- **Release (`signingConfigs.release`):** usa una clave privada independiente de distribución (alias `upload`), configurada exclusivamente mediante variables de entorno:
  - `KEYSTORE_PATH` (opcional; por defecto `${rootDir}/my-upload-key.jks`)
  - `STORE_PASSWORD` (obligatoria)
  - `KEY_PASSWORD` (obligatoria)

El archivo `.gitignore` excluye `*.jks`, `*.keystore`, `*.p12`, `*.pfx`, `*.bks`, `keystore.properties` y `release-signing.properties`. Además, `secrets.ignoreList` en `app/build.gradle.kts` impide que estas variables se inyecten en `BuildConfig`.

---

## 2. Generar la clave de distribución (solo si aún no existe)

> **IMPORTANTE:** No sobrescribas un archivo `.jks` existente si ya distribuiste versiones Release con él. Perder o cambiar la clave impedirá actualizar instalaciones previas (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`).

Ejecuta el siguiente comando fuera del repositorio o en una carpeta segura (por ejemplo, `~/keystores/carrera-wifi-upload-key.jks` o `./my-upload-key.jks` protegido por `.gitignore`):

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -storetype PKCS12 \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -alias upload
```

`keytool` te pedirá de forma interactiva:
1. Contraseña del almacén (`STORE_PASSWORD`) — usa una contraseña robusta y única.
2. Contraseña de la clave (`KEY_PASSWORD`) — en PKCS12 suele coincidir con `STORE_PASSWORD`.
3. Datos del titular (Nombre/Organización/País).

---

## 3. Respaldo seguro de la clave

1. Guarda una copia cifrada de `my-upload-key.jks` en al menos dos ubicaciones seguras fuera de Git (por ejemplo, gestor de contraseñas empresarial + almacenamiento cifrado offline).
2. Registra en tu gestor de contraseñas: `STORE_PASSWORD`, `KEY_PASSWORD`, alias (`upload`) y la huella pública **SHA-256** del certificado:

```bash
keytool -list -v -keystore my-upload-key.jks -alias upload | grep -E "Alias|Valid|SHA256|SHA1"
```

---

## 4. Compilar Release firmada usando variables de entorno

### Linux / macOS
```bash
export KEYSTORE_PATH="/ruta/segura/my-upload-key.jks"
read -s -p "STORE_PASSWORD: " STORE_PASSWORD; echo
export STORE_PASSWORD
read -s -p "KEY_PASSWORD: " KEY_PASSWORD; echo
export KEY_PASSWORD

./gradlew :app:assembleRelease
```

### Windows (PowerShell)
```powershell
$env:KEYSTORE_PATH = "C:\ruta\segura\my-upload-key.jks"
$env:STORE_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
  [Runtime.InteropServices.Marshal]::SecureStringToBSTR((Read-Host "STORE_PASSWORD" -AsSecureString))
)
$env:KEY_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
  [Runtime.InteropServices.Marshal]::SecureStringToBSTR((Read-Host "KEY_PASSWORD" -AsSecureString))
)

.\gradlew.bat :app:assembleRelease
```

La tarea `verifyReleaseSigningConfig` detendrá automáticamente la compilación Release si falta el archivo `.jks` o alguna variable de entorno, o si `KEYSTORE_PATH` apunta accidentalmente a `debug.keystore`.

---

## 5. Verificar firma y compatibilidad de actualización antes de distribuir

1. Verifica firma digital (esquema v2/v3) y certificado público:
   ```bash
   apksigner verify --min-sdk-version 24 --verbose --print-certs app/build/outputs/apk/release/app-release.apk
   ```
2. Verifica metadatos y `versionCode` incremental:
   ```bash
   aapt2 dump badging app/build/outputs/apk/release/app-release.apk | grep -E "^(package:|minSdkVersion|targetSdkVersion|native-code:)"
   ```
3. **Regla de actualizaciones futuras sin pérdida de datos:**
   - Mantén siempre el mismo `applicationId` (`com.aistudio.carrerawifi.fmgjln`).
   - Firma todas las versiones Release futuras con el mismo `my-upload-key.jks` (mismo SHA-256).
   - Incrementa `versionCode` en `app/build.gradle.kts` en cada publicación (`2` -> `3` -> `4`, ...) y actualiza `versionName` de forma coherente (`"1.1"` -> `"1.2"`, ...).
   - Recuerda que una APK **Release** nunca puede actualizar sobre una APK **Debug** ya instalada en el mismo dispositivo (tienen certificados distintos); para pasar de Debug a Release en un teléfono de pruebas, primero debes cambiar de canal de instalación manualmente.
