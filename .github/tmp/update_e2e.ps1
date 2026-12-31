# The installed app of the version before is open while the new installer is asked to take its place.
$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force pics\ui-e2e | Out-Null
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
function Pic($name) {
    try {
        $b = [System.Windows.Forms.SystemInformation]::VirtualScreen
        $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
        [System.Drawing.Graphics]::FromImage($bmp).CopyFromScreen($b.Location, [System.Drawing.Point]::Empty, $b.Size)
        $bmp.Save("$PWD\pics\ui-e2e\$name.png")
    } catch { Write-Host "no picture: $_" }
}
$base = "C:\Temp\my trips été"
New-Item -ItemType Directory -Force $base | Out-Null
$tag = gh release view --repo $env:GITHUB_REPOSITORY --json tagName --jq .tagName
gh release download $tag --repo $env:GITHUB_REPOSITORY --pattern "*Portable.zip" --dir C:\Temp
Expand-Archive C:\Temp\FamilyTravelPlanner-Windows-Portable.zip -DestinationPath $base
$dir = "$base\FamilyTravelPlanner"
"mine" | Set-Content "$dir\note.txt"
"old" | Set-Content "$dir\app\gone.jar"
$old = (Get-FileHash "$dir\app\app.jar").Hash
$new = (Get-FileHash "desktop\build\app-image\FamilyTravelPlanner\app\app.jar").Hash
Write-Host "from $tag $old to $new"
$app = Start-Process "$dir\FamilyTravelPlanner.exe" -PassThru
Start-Sleep 25; Pic "1_old_open"
if ($app.HasExited) { Write-Host "the old app ended with $($app.ExitCode)"; Get-Content "$dir\app\FamilyTravelPlanner.cfg" }
Get-Process FamilyTravelPlanner* | Format-Table Id, ProcessName, Path
$setup = Start-Process "dist\FamilyTravelPlanner-Setup.exe" -ArgumentList "--update --install-dir `"$dir`"" -PassThru
Start-Sleep 40; Pic "2_waiting"
if ((Get-FileHash "$dir\app\app.jar").Hash -ne $old) { throw "changed while the app was open" }
if ($setup.HasExited) { throw "the installer did not wait" }
Get-Process FamilyTravelPlanner | Where-Object Path -like "$base*" | Stop-Process
Start-Sleep 3; Pic "3_copying"
if (-not $setup.WaitForExit(120000)) { Pic "4_stuck"; throw "the installer did not end" }
Write-Host "installer ended with $($setup.ExitCode)"
Start-Sleep 25; Pic "5_new_open"
if ((Get-FileHash "$dir\app\app.jar").Hash -ne $new) { throw "not replaced" }
if (Test-Path "$dir\app\gone.jar") { throw "a part of the old version stayed" }
if ((Get-Content "$dir\note.txt") -ne "mine") { throw "a file of the family is gone" }
$running = Get-Process FamilyTravelPlanner | Where-Object Path -like "$base*"
if (-not $running) { throw "the new version did not open" }
$running | Stop-Process
Get-ChildItem $env:TEMP -Filter FTPSetup_* | ForEach-Object { Write-Host "left: $_" }
Write-Host "UPDATE OK"
# And the way by hand: over the app that is there, with its data known.
$setup = Start-Process "dist\FamilyTravelPlanner-Setup.exe" -PassThru
Start-Sleep 30; Pic "6_by_hand"
Get-Process FamilyTravelPlanner* | Stop-Process -ErrorAction SilentlyContinue
