Param(
    [string]$Version = "6.2.1"
)

$ErrorActionPreference = "Stop"

$RootDir = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$DesktopDir = Join-Path $RootDir "desktop"
$BuildDir = Join-Path $DesktopDir "build"
$DistDir = Join-Path $RootDir "dist"

Write-Host "== Building Family Travel Planner Windows + Custom Liquid Glass Installer v$Version =="

if (Test-Path $BuildDir) { Remove-Item -Recurse -Force $BuildDir }
New-Item -ItemType Directory -Force -Path (Join-Path $BuildDir "classes") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $BuildDir "test-classes") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $BuildDir "input") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $BuildDir "app-image") | Out-Null
New-Item -ItemType Directory -Force -Path $DistDir | Out-Null

$IconPath = Join-Path $DesktopDir "assets\app.ico"
if (-not (Test-Path $IconPath)) {
    python (Join-Path $DesktopDir "scripts\generate_ico.py")
    if ($LASTEXITCODE -ne 0) { throw "generate_ico.py failed" }
}

$JavaSources = (Get-ChildItem (Join-Path $DesktopDir "src\com\example\desktop\*.java")).FullName
& javac --release 21 -encoding UTF-8 -d (Join-Path $BuildDir "classes") $JavaSources
if ($LASTEXITCODE -ne 0) { throw "javac compilation failed" }

& javac --release 21 -encoding UTF-8 -cp (Join-Path $BuildDir "classes") -d (Join-Path $BuildDir "test-classes") (Join-Path $DesktopDir "test\DesktopSelfTest.java")
if ($LASTEXITCODE -ne 0) { throw "DesktopSelfTest compilation failed" }

& java "-Djava.awt.headless=true" -cp "$($BuildDir)\classes;$($BuildDir)\test-classes" com.example.desktop.DesktopSelfTest
if ($LASTEXITCODE -ne 0) { throw "DesktopSelfTest execution failed" }

$AppJar = Join-Path $BuildDir "input\app.jar"
& jar --create --file $AppJar --main-class com.example.desktop.FamilyTravelDesktopApp -C (Join-Path $BuildDir "classes") .
if ($LASTEXITCODE -ne 0) { throw "jar creation failed" }

& java "-Djava.awt.headless=true" -jar $AppJar --smoke-test
if ($LASTEXITCODE -ne 0) { throw "App smoke test failed" }

& java "-Djava.awt.headless=true" -cp $AppJar com.example.desktop.ModernSetupApp --smoke-test
if ($LASTEXITCODE -ne 0) { throw "ModernSetupApp smoke test failed" }

Write-Host "== Creating standalone app-image + Liquid Glass Setup UI launcher via jpackage =="
$LauncherProps = Join-Path $BuildDir "installer-launcher.properties"
$IconForProps = $IconPath -replace '\\', '/'
@(
    "main-class=com.example.desktop.ModernSetupApp"
    "description=Family Travel Planner Liquid Glass Installer"
    "icon=$IconForProps"
) | Set-Content -Path $LauncherProps -Encoding ASCII

$NumericVer = ($Version -replace '[^0-9\.]', '')
& jpackage `
    --type app-image `
    --name "FamilyTravelPlanner" `
    --app-version $NumericVer `
    --vendor "Family Travel Planner" `
    --description "Family Travel Planner Windows Desktop Edition" `
    --input (Join-Path $BuildDir "input") `
    --main-jar "app.jar" `
    --main-class "com.example.desktop.FamilyTravelDesktopApp" `
    --add-launcher "FamilyTravelPlannerSetup=$LauncherProps" `
    --add-modules "java.base,java.desktop,java.logging,java.net.http,jdk.crypto.ec" `
    --icon $IconPath `
    --dest (Join-Path $BuildDir "app-image") `
    --java-options "-Dsun.java2d.dpiaware=true"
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

# Verify embedded SFX footer integrity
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

Write-Host "Built custom Liquid Glass Windows installer successfully ($SetupLen bytes):"
Write-Host "  - $SetupExe ($ExeHash)"
Write-Host "  - $PortableZip ($ZipHash)"
