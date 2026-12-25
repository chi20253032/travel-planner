Param(
    [string]$Version = ""
)

$ErrorActionPreference = "Stop"

$RootDir = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$DesktopDir = Join-Path $RootDir "desktop"
$BuildDir = Join-Path $DesktopDir "build"
$DistDir = Join-Path $RootDir "dist"

if ([string]::IsNullOrWhiteSpace($Version)) {
    $AppBuildFile = Join-Path $RootDir "app\build.gradle.kts"
    if (-not (Test-Path $AppBuildFile)) {
        throw "Could not find app/build.gradle.kts at $AppBuildFile"
    }
    $RawGradle = Get-Content $AppBuildFile -Raw
    if ($RawGradle -match '(?m)^\s*versionName\s*=\s*"([^"]+)"') {
        $Version = $Matches[1].Trim()
    } else {
        throw "Could not parse versionName from $AppBuildFile"
    }
}

Write-Host "== Building Family Travel Planner CMP Windows M3E Installer v$Version =="

if (Test-Path $BuildDir) { Remove-Item -Recurse -Force $BuildDir }
New-Item -ItemType Directory -Force -Path (Join-Path $BuildDir "input") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $BuildDir "app-image") | Out-Null
New-Item -ItemType Directory -Force -Path $DistDir | Out-Null

$IconPath = Join-Path $DesktopDir "assets\app.ico"
if (-not (Test-Path $IconPath)) {
    python (Join-Path $DesktopDir "scripts\generate_ico.py")
    if ($LASTEXITCODE -ne 0) { throw "generate_ico.py failed" }
}

Write-Host "== Running KMP & Compose Multiplatform Desktop tests + packaging UberJar =="
Push-Location $RootDir
try {
    & gradle --no-daemon :shared:desktopTest :desktopApp:test :desktopApp:packageUberJarForCurrentOS --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Gradle CMP desktop build/test failed" }
} finally {
    Pop-Location
}

$UberJar = Get-ChildItem (Join-Path $RootDir "desktopApp\build\compose\jars\FamilyTravelPlanner-*.jar") | Select-Object -First 1
if (-not $UberJar) {
    throw "Compose Multiplatform UberJar not found under desktopApp\build\compose\jars"
}

$AppJar = Join-Path $BuildDir "input\app.jar"
Copy-Item -Force $UberJar.FullName $AppJar

& java "-Djava.awt.headless=true" -jar $AppJar --smoke-test
if ($LASTEXITCODE -ne 0) { throw "CMP Desktop smoke test failed" }

& java "-Djava.awt.headless=true" -jar $AppJar --setup --smoke-test
if ($LASTEXITCODE -ne 0) { throw "CMP Setup wizard smoke test failed" }

& java "-Djava.awt.headless=true" -cp $AppJar com.example.desktop.SetupMainKt --smoke-test
if ($LASTEXITCODE -ne 0) { throw "CMP SetupMainKt smoke test failed" }

Write-Host "== Creating standalone app-image + M3E Setup launcher via jpackage =="
$LauncherProps = Join-Path $BuildDir "installer-launcher.properties"
$IconForProps = $IconPath -replace '\\', '/'
@(
    "main-class=com.example.desktop.SetupMainKt"
    "description=Family Travel Planner M3E Installer"
    "icon=$IconForProps"
) | Set-Content -Path $LauncherProps -Encoding ASCII

# The runtime brings an archive of its own classes, and the first run leaves one with those of the app next to
# it, so that every later start takes about half as long.
$NumericVer = ($Version -replace '[^0-9\.]', '')
& jpackage `
    --type app-image `
    --name "FamilyTravelPlanner" `
    --app-version $NumericVer `
    --vendor "Family Travel Planner" `
    --description "Family Travel Planner CMP Desktop Edition" `
    --input (Join-Path $BuildDir "input") `
    --main-jar "app.jar" `
    --main-class "com.example.desktop.MainKt" `
    --add-launcher "FamilyTravelPlannerSetup=$LauncherProps" `
    --add-modules "java.base,java.desktop,java.instrument,java.logging,java.management,java.naming,java.net.http,java.sql,java.xml,jdk.crypto.cryptoki,jdk.crypto.ec,jdk.httpserver,jdk.unsupported" `
    --jlink-options "--strip-debug --no-man-pages --no-header-files --generate-cds-archive" `
    --icon $IconPath `
    --dest (Join-Path $BuildDir "app-image") `
    --java-options "-Dsun.java2d.dpiaware=true" `
    --java-options "-XX:+AutoCreateSharedArchive" `
    --java-options '-XX:SharedArchiveFile=$APPDIR\startup.jsa' `
    --java-options "-Xshare:auto" `
    --java-options "-Xlog:disable" `
    --java-options "-Xlog:all=error:stderr"
if ($LASTEXITCODE -ne 0) { throw "jpackage app-image failed" }

$AppImageDir = Join-Path $BuildDir "app-image\FamilyTravelPlanner"
if (-not (Test-Path (Join-Path $AppImageDir "FamilyTravelPlanner.exe"))) {
    throw "Main launcher executable missing"
}
if (-not (Test-Path (Join-Path $AppImageDir "FamilyTravelPlannerSetup.exe"))) {
    throw "Custom Liquid Glass setup launcher executable missing"
}

$PortableZip = Join-Path $DistDir "FamilyTravelPlanner-Windows-Portable.zip"
if (Test-Path $PortableZip) { Remove-Item -Force $PortableZip }
Compress-Archive -Path $AppImageDir -DestinationPath $PortableZip -CompressionLevel Optimal

$ZipHash = (Get-FileHash -Path $PortableZip -Algorithm SHA256).Hash.ToLower()
Set-Content -Path "$PortableZip.sha256" -Value "$ZipHash  FamilyTravelPlanner-Windows-Portable.zip" -NoNewline

Write-Host "== Compiling native SFX Bootstrapper & packing single-file Setup.exe =="
$CscExe = Join-Path $env:WINDIR "Microsoft.NET\Framework64\v4.0.30319\csc.exe"
if (-not (Test-Path $CscExe)) {
    throw ".NET Framework csc.exe compiler not found at $CscExe"
}

$BootstrapperCs = Join-Path $DesktopDir "installer\SetupBootstrapper.cs"
$StubExe = Join-Path $BuildDir "SetupStub.exe"
& $CscExe /nologo /target:winexe /optimize+ "/win32icon:$IconPath" `
    /r:System.IO.Compression.dll `
    /r:System.IO.Compression.FileSystem.dll `
    /r:System.Windows.Forms.dll `
    "/out:$StubExe" $BootstrapperCs
if ($LASTEXITCODE -ne 0) { throw "csc.exe bootstrapper compile failed" }

$SetupExe = Join-Path $DistDir "FamilyTravelPlanner-Setup.exe"
if (Test-Path $SetupExe) { Remove-Item -Force $SetupExe }

$OutStream = [System.IO.File]::Open($SetupExe, [System.IO.FileMode]::Create, [System.IO.FileAccess]::Write)
try {
    $StubBytes = [System.IO.File]::ReadAllBytes($StubExe)
    $OutStream.Write($StubBytes, 0, $StubBytes.Length)

    $ZipStream = [System.IO.File]::OpenRead($PortableZip)
    try {
        $ZipLength = [int64]$ZipStream.Length
        $ZipStream.CopyTo($OutStream)
    } finally {
        $ZipStream.Dispose()
    }

    $LenBytes = [System.BitConverter]::GetBytes($ZipLength)
    $MagicBytes = [System.Text.Encoding]::ASCII.GetBytes("FTPSFX61")
    $OutStream.Write($LenBytes, 0, 8)
    $OutStream.Write($MagicBytes, 0, 8)
} finally {
    $OutStream.Dispose()
}

$SetupLen = (Get-Item $SetupExe).Length
$VerifyStream = [System.IO.File]::OpenRead($SetupExe)
try {
    $VerifyStream.Seek(-8, [System.IO.SeekOrigin]::End) | Out-Null
    $TagBuf = New-Object byte[] 8
    $VerifyStream.Read($TagBuf, 0, 8) | Out-Null
    $TagStr = [System.Text.Encoding]::ASCII.GetString($TagBuf)
    if ($TagStr -ne "FTPSFX61") {
        throw "SFX footer verification failed (got '$TagStr')"
    }
} finally {
    $VerifyStream.Dispose()
}

$ExeHash = (Get-FileHash -Path $SetupExe -Algorithm SHA256).Hash.ToLower()
Set-Content -Path "$SetupExe.sha256" -Value "$ExeHash  FamilyTravelPlanner-Setup.exe" -NoNewline

Write-Host "Built CMP Liquid Glass Windows installer successfully ($SetupLen bytes):"
Write-Host "  - $SetupExe ($ExeHash)"
Write-Host "  - $PortableZip ($ZipHash)"
