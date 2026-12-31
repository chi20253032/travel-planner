# The app as it really runs on Windows: every tab, the windows of its own, and what it asks of the processor.
New-Item -ItemType Directory -Force pics\ui-e2e | Out-Null
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
Add-Type @"
using System; using System.Runtime.InteropServices;
public class W { [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h); [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int n);
[DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y); [DllImport("user32.dll")] public static extern void mouse_event(uint f, uint x, uint y, int d, UIntPtr e); }
"@
function Pic($name) {
    $b = [System.Windows.Forms.SystemInformation]::VirtualScreen
    $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
    [System.Drawing.Graphics]::FromImage($bmp).CopyFromScreen($b.Location, [System.Drawing.Point]::Empty, $b.Size)
    $bmp.Save("$PWD\pics\ui-e2e\$name.png")
}
Get-Process WindowsTerminal, OpenConsole -ErrorAction SilentlyContinue | ForEach-Object { [W]::ShowWindow($_.MainWindowHandle, 6) | Out-Null }
$exe = "desktop\build\app-image\FamilyTravelPlanner\FamilyTravelPlanner.exe"
$file = "$env:APPDATA\FamilyTravelPlanner\planner_state.json"
Get-Process FamilyTravelPlanner* | Stop-Process -ErrorAction SilentlyContinue
if (-not (Test-Path $file)) { Start-Process $exe; Start-Sleep 15; Get-Process FamilyTravelPlanner* | Stop-Process }
foreach ($look in "LIQUID", "M3E") {
    $json = Get-Content $file -Raw -Encoding utf8 | ConvertFrom-Json -AsHashtable
    $json.prefs.onboardingCompleted = $true; $json.prefs.uiStyleCode = $look; $json.prefs.appLanguageCode = "ja"
    [IO.File]::WriteAllText($file, ($json | ConvertTo-Json -Depth 40))
    $t = Get-Date
    $app = Start-Process $exe -PassThru
    while (-not (Get-Process FamilyTravelPlanner | Where-Object MainWindowHandle -ne 0)) { Start-Sleep -Milliseconds 100 }
    Write-Host "LOOK $look window after $([int]((Get-Date) - $t).TotalMilliseconds) ms"
    Start-Sleep 14
    $p = Get-Process FamilyTravelPlanner | Where-Object MainWindowHandle -ne 0 | Select-Object -First 1
    [W]::SetForegroundWindow($p.MainWindowHandle) | Out-Null
    [System.Windows.Forms.SendKeys]::SendWait("{F15}")
    foreach ($i in 1..7) {
        [System.Windows.Forms.SendKeys]::SendWait("^$i"); Start-Sleep 5; Pic "$($look)_$i"
    }
    [System.Windows.Forms.SendKeys]::SendWait("^1"); Start-Sleep 8
    $p.Refresh(); $c = $p.CPU; Start-Sleep 15; $p.Refresh()
    Write-Host "LOOK $look at rest: $([math]::Round(($p.CPU - $c) / 15 * 100)) % of one core, memory $([int]($p.WorkingSet64 / 1MB)) MB"
    Start-Sleep 14; $p.Refresh(); $c = $p.CPU; Start-Sleep 10; $p.Refresh()
    Write-Host "LOOK $look untouched for a while: $([math]::Round(($p.CPU - $c) / 10 * 100)) % of one core"
    [W]::ShowWindow($p.MainWindowHandle, 6) | Out-Null; Start-Sleep 4
    $p.Refresh(); $c = $p.CPU; Start-Sleep 10; $p.Refresh()
    Write-Host "LOOK $look put away: $([math]::Round(($p.CPU - $c) / 10 * 100)) % of one core"
    [W]::ShowWindow($p.MainWindowHandle, 9) | Out-Null; Start-Sleep 3
    [System.Windows.Forms.SendKeys]::SendWait("^k"); Start-Sleep 4; Pic "$($look)_search"; [System.Windows.Forms.SendKeys]::SendWait("{ESC}"); Start-Sleep 1
    [System.Windows.Forms.SendKeys]::SendWait("^+m"); Start-Sleep 6; Pic "$($look)_map"; [System.Windows.Forms.SendKeys]::SendWait("%{F4}"); Start-Sleep 1
    $p.CloseMainWindow() | Out-Null
    if (-not $p.WaitForExit(8000)) { Write-Host "LOOK $look did not close"; Get-Process FamilyTravelPlanner* | Stop-Process }
}
