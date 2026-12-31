# The release as a family gets it: does the app open, does the installer open?
New-Item -ItemType Directory -Force pics | Out-Null
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
function Pic($name) {
    $b = [System.Windows.Forms.SystemInformation]::VirtualScreen
    $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
    [System.Drawing.Graphics]::FromImage($bmp).CopyFromScreen($b.Location, [System.Drawing.Point]::Empty, $b.Size)
    $bmp.Save("$PWD\pics\$name.png")
    magick "$PWD\pics\$name.png" -resize 900x -quality 70 s.jpg
    $t = [Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\s.jpg"))
    Write-Host "SHOT $name.png $($t.Length)"
    for ($i = 0; $i -lt $t.Length; $i += 4000) { Write-Host "SHOTB $($t.Substring($i, [Math]::Min(4000, $t.Length - $i)))" }
}
gh release download v28.0.0 --repo $env:GITHUB_REPOSITORY --pattern "*Portable.zip" --pattern "*Setup.exe" --dir C:\Temp
Expand-Archive C:\Temp\FamilyTravelPlanner-Windows-Portable.zip -DestinationPath C:\Temp\plain
$dir = "C:\Temp\plain\FamilyTravelPlanner"
$app = Start-Process "$dir\FamilyTravelPlanner.exe" -PassThru
Start-Sleep 25
Write-Host "app ended: $($app.HasExited) $($app.ExitCode)"
Get-Process FamilyTravelPlanner* | Format-Table Id, ProcessName, Path
Pic "app"
Get-Process FamilyTravelPlanner* | Stop-Process -ErrorAction SilentlyContinue
& "$dir\runtime\bin\java.exe" -version
Get-Content "$dir\app\FamilyTravelPlanner.cfg"
$setup = Start-Process C:\Temp\FamilyTravelPlanner-Setup.exe -PassThru
Start-Sleep 35
Write-Host "setup ended: $($setup.HasExited) $($setup.ExitCode)"
Pic "setup"
