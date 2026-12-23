<#
.SYNOPSIS
    Compila Carrera WiFi - Edicion PC (Release) y genera el instalador nativo
    de Windows x64 mediante jpackage (JDK 21) + Inno Setup 6.

.DESCRIPTION
    Ejecutar en Windows 10 o Windows 11 de 64 bits con JDK 21 y Gradle instalados.
    No modifica ningun archivo del proyecto Android.

.PARAMETER AppVersion
    Version comercial del instalador (por defecto toma pcAppVersion de gradle.properties o 1.0.0).

.PARAMETER AppPublisher
    Nombre del editor/publicador (editable).

.PARAMETER AppCopyright
    Texto de copyright (editable).

.PARAMETER SkipTests
    Omite la ejecucion de pruebas unitarias antes de empaquetar (no recomendado para releases).
#>
[CmdletBinding()]
param(
    [string]$AppVersion = "",
    [string]$AppPublisher = "",
    [string]$AppCopyright = "",
    [switch]$SkipTests
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$PcEditionDir = (Resolve-Path (Join-Path $ScriptDir "..\..")).Path
$PropsFile = Join-Path $PcEditionDir "gradle.properties"
$LogDir = Join-Path $PcEditionDir "build\windows-release-logs"
$OutputDir = Join-Path $PcEditionDir "build\windows-installer"
New-Item -ItemType Directory -Force -Path $LogDir | Out-Null
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null

# Leer valores editables desde pc-edition/gradle.properties si no fueron pasados por parametro
$Props = @{}
if (Test-Path $PropsFile) {
    Get-Content $PropsFile -Encoding UTF8 | ForEach-Object {
        $line = $_.Trim()
        if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
            $parts = $line.Split("=", 2)
            $rawVal = $parts[1].Trim()
            $decodedVal = [regex]::Replace($rawVal, '\\u([0-9a-fA-F]{4})', { param($m) [char][convert]::ToInt32($m.Groups[1].Value, 16) })
            $Props[$parts[0].Trim()] = $decodedVal
        }
    }
}

if (-not $AppVersion) { $AppVersion = if ($Props.ContainsKey("pcAppVersion")) { $Props["pcAppVersion"] } else { "1.0.0" } }
if (-not $AppPublisher) { $AppPublisher = if ($Props.ContainsKey("pcAppPublisher")) { $Props["pcAppPublisher"] } else { "Nestor Vega" } }
if (-not $AppCopyright) { $AppCopyright = if ($Props.ContainsKey("pcAppCopyright")) { $Props["pcAppCopyright"] } else { "Copyright (c) 2026 Nestor Vega - Carrera WiFi" } }
$AppCommercialName = if ($Props.ContainsKey("pcAppCommercialName")) { $Props["pcAppCommercialName"] } else { "Carrera WiFi $([char]0x2013) Edici$([char]0x00F3)n PC" }
$AppExecutableName = if ($Props.ContainsKey("pcAppExecutableName")) { $Props["pcAppExecutableName"] } else { "CarreraWiFiPC" }
$AppUpgradeUuid = if ($Props.ContainsKey("pcAppUpgradeUuid")) { $Props["pcAppUpgradeUuid"] } else { "8E4B7C2A-9D31-4F62-B5C8-2D4E9A7F1034" }

Write-Host "============================================================" -ForegroundColor Cyan
Write-Host " $AppCommercialName v$AppVersion - Compilacion Windows x64" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan

# 1. Verificar JDK 21 y jpackage
$JavaCmd = Get-Command java -ErrorAction SilentlyContinue
if (-not $JavaCmd) { throw "No se encontro 'java' en PATH. Instala Temurin/OpenJDK 21 (x64)." }
$JpackageCmd = Get-Command jpackage -ErrorAction SilentlyContinue
if (-not $JpackageCmd) { throw "No se encontro 'jpackage' en PATH. Asegurate de usar un JDK 21 completo (no JRE)." }
Write-Host "[OK] Java: $($JavaCmd.Source)"
Write-Host "[OK] jpackage: $($JpackageCmd.Source)"

# 2. Localizar Gradle o gradlew.bat
$RepoRoot = (Resolve-Path (Join-Path $PcEditionDir "..")).Path
$GradlewBat = Join-Path $RepoRoot "gradlew.bat"
$GradleCmd = Get-Command gradle -ErrorAction SilentlyContinue
if (Test-Path $GradlewBat) {
    $GradleRunner = $GradlewBat
} elseif ($GradleCmd) {
    $GradleRunner = $GradleCmd.Source
} else {
    throw "No se encontro gradlew.bat ni gradle en PATH."
}
Write-Host "[OK] Gradle: $GradleRunner"

$GradleArgsBase = @(
    "-p", $PcEditionDir,
    "-PpcAppVersion=$AppVersion",
    "-PpcAppPublisher=$AppPublisher",
    "-PpcAppCopyright=$AppCopyright",
    "--no-daemon",
    "--console=plain"
)

function Invoke-TimedProcess {
    param(
        [Parameter(Mandatory = $true)][string]$FilePath,
        [Parameter(Mandatory = $true)][string[]]$ArgumentList,
        [string]$WorkingDirectory = "",
        [int]$TimeoutSeconds = 60,
        [string]$Description = "Proceso"
    )
    $startParams = @{
        FilePath     = $FilePath
        ArgumentList = $ArgumentList
        PassThru     = $true
    }
    if ($WorkingDirectory) {
        $startParams.WorkingDirectory = $WorkingDirectory
    }
    $proc = Start-Process @startParams
    if (-not $proc.WaitForExit($TimeoutSeconds * 1000)) {
        try { $proc.Kill($true) } catch { try { $proc.Kill() } catch {} }
        $proc.WaitForExit(5000) | Out-Null
        throw "$Description excedio el tiempo limite de $TimeoutSeconds segundos (PID=$($proc.Id))."
    }
    $proc.WaitForExit()
    return $proc.ExitCode
}

# 3. Pruebas, verificacion de metadatos e imagen autonoma jpackage (JDK 21) en una sola ejecucion sin daemon
if (-not $SkipTests) {
    Write-Host "`n[1/3] Ejecutando pruebas automatizadas, verificacion de metadatos e imagen autonoma jpackage (JDK 21)..." -ForegroundColor Yellow
    & $GradleRunner @GradleArgsBase test verifyPackagingMetadata createDistributable | Tee-Object -FilePath (Join-Path $LogDir "01_gradle_tests_and_distributable.log")
    if ($LASTEXITCODE -ne 0) { throw "Las pruebas, la verificacion de metadatos o createDistributable fallaron (exit=$LASTEXITCODE)." }
} else {
    Write-Host "`n[1/3] Generando imagen autonoma Windows x64 (jpackage + runtime JDK 21)..." -ForegroundColor Yellow
    & $GradleRunner @GradleArgsBase createDistributable | Tee-Object -FilePath (Join-Path $LogDir "01_gradle_distributable.log")
    if ($LASTEXITCODE -ne 0) { throw "createDistributable fallo (exit=$LASTEXITCODE)." }
}

$AppImageDir = Join-Path $PcEditionDir "build\compose\binaries\main\app\$AppExecutableName"
$AppExe = Join-Path $AppImageDir "$AppExecutableName.exe"
if (-not (Test-Path $AppExe)) {
    throw "No se encontro el ejecutable esperado tras jpackage: $AppExe"
}
Write-Host "[OK] Ejecutable nativo generado: $AppExe"

# 4. Verificacion automatizada de arranque y recursos empaquetados (sin Gradle, con timeout)
Write-Host "`n[2/3] Verificando arranque autonomo y carga de recursos desde el ejecutable..." -ForegroundColor Yellow
$VerifyReport = Join-Path $LogDir "03_verify_install_report.txt"
if (Test-Path $VerifyReport) { Remove-Item $VerifyReport -Force }
$VerifyExit = Invoke-TimedProcess `
    -FilePath $AppExe `
    -ArgumentList @("--verify-install", "--verify-report=$VerifyReport") `
    -WorkingDirectory $env:TEMP `
    -TimeoutSeconds 60 `
    -Description "Verificacion autonoma --verify-install"
if ($VerifyExit -ne 0) {
    throw "La verificacion autonoma --verify-install fallo con codigo $VerifyExit."
}
if (-not (Test-Path $VerifyReport)) {
    throw "El ejecutable no escribio el informe de verificacion en $VerifyReport."
}
Get-Content $VerifyReport -Encoding UTF8 | Write-Host

# 5. Crear paquete portable ZIP
$PortableZip = Join-Path $OutputDir "$AppExecutableName-$AppVersion-Portable-x64.zip"
if (Test-Path $PortableZip) { Remove-Item $PortableZip -Force }
Compress-Archive -Path "$AppImageDir\*" -DestinationPath $PortableZip -CompressionLevel Optimal
Write-Host "[OK] Paquete portable generado: $PortableZip"

# 6. Compilar instalador nativo .exe con Inno Setup 6 (ISCC.exe)
Write-Host "`n[3/3] Compilando instalador Windows .exe con Inno Setup 6..." -ForegroundColor Yellow
$IsccCandidates = @(
    (Get-Command iscc -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source -ErrorAction SilentlyContinue),
    "${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe",
    "$env:ProgramFiles\Inno Setup 6\ISCC.exe",
    "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe"
) | Where-Object { $_ -and (Test-Path $_) }

$IsccExe = $IsccCandidates | Select-Object -First 1
if (-not $IsccExe) {
    throw "No se encontro Inno Setup 6 (ISCC.exe). Instalalo desde https://jrsoftware.org/isinfo.php o usa GitHub Actions (pc-windows-release.yml)."
}

$IssFile = Join-Path $ScriptDir "CarreraWiFiPC.iss"
& $IsccExe `
    "/DAppCommercialName=$AppCommercialName" `
    "/DAppExecutableName=$AppExecutableName" `
    "/DAppVersion=$AppVersion" `
    "/DAppPublisher=$AppPublisher" `
    "/DAppCopyright=$AppCopyright" `
    "/DAppUpgradeUuid=$AppUpgradeUuid" `
    "/DSourceDir=$AppImageDir" `
    "/DOutputDir=$OutputDir" `
    $IssFile | Tee-Object -FilePath (Join-Path $LogDir "04_inno_setup.log")

if ($LASTEXITCODE -ne 0) {
    throw "Inno Setup (ISCC.exe) fallo con codigo $LASTEXITCODE."
}

$InstallerExe = Join-Path $OutputDir "$AppExecutableName-$AppVersion-Setup-x64.exe"
if (-not (Test-Path $InstallerExe)) {
    throw "No se encontro el instalador esperado: $InstallerExe"
}

# 8. Generar resumen de integridad SHA-256
$ChecksumsFile = Join-Path $OutputDir "SHA256SUMS.txt"
$HashInstaller = (Get-FileHash -Algorithm SHA256 -Path $InstallerExe).Hash.ToLowerInvariant()
$HashPortable = (Get-FileHash -Algorithm SHA256 -Path $PortableZip).Hash.ToLowerInvariant()
@(
    "$HashInstaller  $(Split-Path -Leaf $InstallerExe)",
    "$HashPortable  $(Split-Path -Leaf $PortableZip)"
) | Set-Content -Path $ChecksumsFile -Encoding UTF8

Write-Host "`n============================================================" -ForegroundColor Green
Write-Host " COMPILACION WINDOWS COMPLETADA (SIN FIRMA DIGITAL / UNSIGNED)" -ForegroundColor Green
Write-Host " Instalador : $InstallerExe" -ForegroundColor Green
Write-Host " Portable   : $PortableZip" -ForegroundColor Green
Write-Host " SHA-256    : $ChecksumsFile" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
