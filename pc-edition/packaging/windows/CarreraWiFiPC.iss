; ============================================================================
; Carrera WiFi – Edición PC — Instalador Nativo Windows x64 (Inno Setup 6)
; ============================================================================
; Instalador completamente offline que empaqueta la imagen autónoma de jpackage
; (ejecutable nativo + runtime JDK 21 + todos los recursos gráficos, audio y
; tipografías). El usuario final NO necesita instalar Java ni Gradle.
;
; ESTADO DE FIRMA DIGITAL:
; Este instalador se distribuye SIN FIRMA DIGITAL (unsigned) por defecto, ya
; que no se incluye certificado comercial Authenticode en el repositorio.
; No se declara SignTool ni se simula firma digital.
;
; Parámetros personalizables desde línea de comandos (ISCC.exe):
;   /DAppVersion=1.0.0
;   /DAppPublisher="Nestor Vega"
;   /DAppCopyright="Copyright (c) 2026 Nestor Vega - Carrera WiFi"
;   /DSourceDir="..\..\build\compose\binaries\main\app\CarreraWiFiPC"
;   /DOutputDir="..\..\build\windows-installer"
; ============================================================================

#ifndef AppCommercialName
  #define AppCommercialName "Carrera WiFi – Edición PC"
#endif

#ifndef AppExecutableName
  #define AppExecutableName "CarreraWiFiPC"
#endif

#ifndef AppVersion
  #define AppVersion "1.0.0"
#endif

#ifndef AppPublisher
  #define AppPublisher "Nestor Vega"
#endif

#ifndef AppCopyright
  #define AppCopyright "Copyright (c) 2026 Nestor Vega - Carrera WiFi"
#endif

#ifndef AppUpgradeUuid
  #define AppUpgradeUuid "8E4B7C2A-9D31-4F62-B5C8-2D4E9A7F1034"
#endif

#ifndef SourceDir
  #define SourceDir "..\..\build\compose\binaries\main\app\CarreraWiFiPC"
#endif

#ifndef OutputDir
  #define OutputDir "..\..\build\windows-installer"
#endif

[Setup]
; Identificador estable de aplicación para actualizaciones 1.0.0 -> 1.1.0 -> 1.x.x
; sin duplicar instalaciones ni borrar datos de usuario.
AppId={{{#AppUpgradeUuid}}}
AppName={#AppCommercialName}
AppVersion={#AppVersion}
AppVerName={#AppCommercialName} {#AppVersion}
AppPublisher={#AppPublisher}
AppCopyright={#AppCopyright}
VersionInfoVersion={#AppVersion}.0
VersionInfoProductName={#AppCommercialName}
VersionInfoCompany={#AppPublisher}
VersionInfoCopyright={#AppCopyright}
VersionInfoDescription=Instalador oficial sin conexión de {#AppCommercialName}

; Compatibilidad exclusiva Windows 10 y Windows 11 de 64 bits (x64)
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0.17763

; Instalación guiada con selección libre de carpeta de destino
DefaultDirName={autopf}\{#AppExecutableName}
DefaultGroupName={#AppCommercialName}
DisableProgramGroupPage=auto
DisableDirPage=no
UsePreviousAppDir=yes
UsePreviousGroup=yes
UsePreviousTasks=yes

; Permite instalar en Equipo (requiere elevación) o Solo usuario actual si no hay permisos admin,
; y acepta /ALLUSERS o /CURRENTUSER en despliegues silenciosos/automatizados sin diálogo bloqueante.
PrivilegesRequired=admin
PrivilegesRequiredOverridesAllowed=commandline dialog

; Apariencia, ícono propio e información en español
SetupIconFile=..\icons\carrera_wifi_pc.ico
UninstallDisplayIcon={app}\{#AppExecutableName}.exe
UninstallDisplayName={#AppCommercialName}
InfoBeforeFile=LEEME_INSTALADOR.txt
WizardStyle=modern

; Compresión offline de alta eficiencia (instalador autocontenido en un solo .exe)
OutputDir={#OutputDir}
OutputBaseFilename={#AppExecutableName}-{#AppVersion}-Setup-x64
Compression=lzma2/max
SolidCompression=yes
DiskSpanning=no

; Cierre ordenado si el juego se encuentra en ejecución al actualizar o desinstalar
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "spanish"; MessagesFile: "compiler:Languages\Spanish.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
; Copia íntegra de la imagen autónoma generada por jpackage (ejecutable + runtime JDK 21 + app/)
Source: "{#SourceDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
; Menú Inicio
Name: "{group}\{#AppCommercialName}"; Filename: "{app}\{#AppExecutableName}.exe"; WorkingDir: "{app}"; IconFilename: "{app}\{#AppExecutableName}.exe"; Comment: "Iniciar {#AppCommercialName}"
Name: "{group}\Desinstalar {#AppCommercialName}"; Filename: "{uninstallexe}"; Comment: "Desinstalar {#AppCommercialName} conservando las partidas guardadas"

; Escritorio (opcional, habilitado por defecto)
Name: "{autodesktop}\{#AppCommercialName}"; Filename: "{app}\{#AppExecutableName}.exe"; WorkingDir: "{app}"; IconFilename: "{app}\{#AppExecutableName}.exe"; Tasks: desktopicon; Comment: "Jugar {#AppCommercialName}"

[Run]
Filename: "{app}\{#AppExecutableName}.exe"; Description: "Ejecutar {#AppCommercialName} ahora"; Flags: nowait postinstall skipifsilent

[UninstallDelete]
; Limpieza únicamente de archivos temporales si existieran dentro de la carpeta del programa.
; NUNCA se agrega {userappdata}\CarreraWiFiPC aquí para proteger partidas y configuraciones.
Type: files; Name: "{app}\*.log"

[Code]
// ---------------------------------------------------------------------------
// Protección estricta de datos de usuario (%APPDATA%\CarreraWiFiPC)
// ---------------------------------------------------------------------------
// - Al ACTUALIZAR a una nueva versión: los datos en %APPDATA%\CarreraWiFiPC
//   NUNCA se modifican ni eliminan; el juego aplica migración segura al iniciar.
// - Al DESINSTALAR en modo silencioso (/VERYSILENT): los datos se conservan
//   siempre intactos.
// - Al DESINSTALAR en modo interactivo: por defecto se conservan las partidas;
//   solo se eliminan si el usuario confirma explícitamente que desea borrarlas.
// ---------------------------------------------------------------------------
procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
var
  SaveDir: String;
  Answer: Integer;
begin
  if CurUninstallStep = usPostUninstall then
  begin
    SaveDir := ExpandConstant('{userappdata}\CarreraWiFiPC');
    if DirExists(SaveDir) then
    begin
      if not UninstallSilent then
      begin
        Answer := MsgBox(
          '¿Deseás conservar tus partidas guardadas, compras, estadísticas y configuración de Carrera WiFi – Edición PC?' + #13#10 + #13#10 +
          'Ubicación: ' + SaveDir + #13#10 + #13#10 +
          '• Pulsá SÍ para CONSERVAR tu progreso (recomendado).' + #13#10 +
          '• Pulsá NO para eliminar también las partidas guardadas.',
          mbConfirmation,
          MB_YESNO or MB_DEFBUTTON1
        );
        if Answer = IDNO then
        begin
          DelTree(SaveDir, True, True, True);
        end;
      end;
    end;
  end;
end;
