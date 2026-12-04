Param(
    [string]$Version = "6.1.0"
)

$ErrorActionPreference = "Stop"

$RootDir = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$DesktopDir = Join-Path $RootDir "desktop"
$BuildDir = Join-Path $DesktopDir "build"
$DistDir = Join-Path $RootDir "dist"

Write-Host "== Building Family Travel Planner Windows v$Version =="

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
if ($LASTEXITCODE -ne 0) { throw "JAR smoke test failed" }

Write-Host "== Creating standalone Windows app-image via jpackage =="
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
    --icon $IconPath `
    --dest (Join-Path $BuildDir "app-image") `
    --java-options "-Dsun.java2d.dpiaware=true"
if ($LASTEXITCODE -ne 0) { throw "jpackage app-image failed" }

$PortableZip = Join-Path $DistDir "FamilyTravelPlanner-Windows-Portable.zip"
if (Test-Path $PortableZip) { Remove-Item -Force $PortableZip }
Compress-Archive -Path (Join-Path $BuildDir "app-image\FamilyTravelPlanner") -DestinationPath $PortableZip -CompressionLevel Optimal

$ZipHash = (Get-FileHash -Path $PortableZip -Algorithm SHA256).Hash.ToLower()
Set-Content -Path "$PortableZip.sha256" -Value "$ZipHash  FamilyTravelPlanner-Windows-Portable.zip" -NoNewline

Write-Host "== Building FamilyTravelPlanner-Setup.exe via Inno Setup =="
$Iscc = $null
$IsccCmd = Get-Command "ISCC.exe" -ErrorAction SilentlyContinue
if ($IsccCmd) {
    $Iscc = $IsccCmd.Source
} else {
    $Candidates = @(
        "${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe",
        "$env:ProgramFiles\Inno Setup 6\ISCC.exe",
        "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe"
    )
    foreach ($c in $Candidates) {
        if (Test-Path $c) { $Iscc = $c; break }
    }
}
if (-not $Iscc) { throw "Inno Setup 6 (ISCC.exe) not found!" }

$IssPath = Join-Path $DesktopDir "installer\FamilyTravelPlanner.iss"
& $Iscc "/DMyAppVersion=$NumericVer" $IssPath
if ($LASTEXITCODE -ne 0) { throw "ISCC.exe installer build failed" }

$SetupExe = Join-Path $DistDir "FamilyTravelPlanner-Setup.exe"
if (-not (Test-Path $SetupExe)) { throw "Expected installer missing at $SetupExe" }
$ExeHash = (Get-FileHash -Path $SetupExe -Algorithm SHA256).Hash.ToLower()
Set-Content -Path "$SetupExe.sha256" -Value "$ExeHash  FamilyTravelPlanner-Setup.exe" -NoNewline

Write-Host "Built successfully:"
Write-Host "  - $SetupExe ($ExeHash)"
Write-Host "  - $PortableZip ($ZipHash)"
