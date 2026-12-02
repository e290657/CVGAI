# CVGAI: open MuMu instance (visible window) + enable TalkBack + install/launch the APP.
# Reused logic from E:\YOUXI\YYDS\app\scripts\open-mumu.ps1 (same machine, proven).
# IMPORTANT: always launch with a visible window; headless has no audio -> TalkBack/TTS silent.
# Usage:
#   pwsh -ExecutionPolicy Bypass -File open-cvgai-mumu.ps1            # start emulator + app
#   ... -Install                                                     # reinstall APK first
#   ... -VmIndex 2                                                   # choose instance
param(
  [int]$VmIndex = 2,
  [switch]$Install,
  [switch]$Scrcpy,
  [string]$Adb = "E:\B\MuMu\nx_main\adb.exe",
  [string]$MumuCli = "E:\B\MuMu\nx_main\mumu-cli.exe",
  [string]$Apk = "E:\youxi\CVGAI\code\converge-mvp\app\build\outputs\apk\debug\app-debug.apk",
  [string]$Package = "com.cvgai.app",
  [string]$Activity = "com.cvgai.app/.MainActivity"
)
$ErrorActionPreference = "Stop"

function Step($t) { Write-Host "==> $t" -ForegroundColor Cyan }

if (!(Test-Path $Adb)) { throw "adb not found: $Adb" }
$hasCli = Test-Path $MumuCli

function Get-MumuInfo([int]$idx) {
  if (!$hasCli) { return $null }
  try {
    $raw = (& $MumuCli info --vmindex $idx 2>$null | Out-String)
    if ($raw -match '"errmsg"') { return $null }
    return ($raw | ConvertFrom-Json)
  } catch { return $null }
}

function Test-Booted([string]$dev) {
  try {
    $v = & $Adb -s $dev shell getprop sys.boot_completed 2>$null
    return (($v -join "").Trim() -eq "1")
  } catch { return $false }
}

# 1) start instance with window
$info = Get-MumuInfo $VmIndex
if (!$info -or !$info.is_android_started) {
  if (!$hasCli) { throw "emulator not running and mumu-cli missing: $MumuCli" }
  Step "launch MuMu instance $VmIndex (windowed)"
  & $MumuCli control --vmindex $VmIndex launch | Out-Null
  $deadline = (Get-Date).AddSeconds(240)
  while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 3
    $info = Get-MumuInfo $VmIndex
    if ($info -and $info.is_android_started) { break }
  }
  if (!$info -or !$info.is_android_started) { throw "MuMu start timeout; open it manually and rerun" }
} else {
  Step "MuMu instance $VmIndex already running"
}
if ($hasCli) { & $MumuCli control --vmindex $VmIndex show_window 2>$null | Out-Null }

# 2) resolve adb port dynamically (never hardcode)
$port = 0
if ($info -and $info.adb_port) { $port = [int]$info.adb_port }
$dev = if ($port -gt 0) { "127.0.0.1:$port" } else { "127.0.0.1:16384" }
Step "connect $dev"
& $Adb connect $dev | Out-Null

$deadline = (Get-Date).AddSeconds(180)
while ((Get-Date) -lt $deadline -and !(Test-Booted $dev)) { Start-Sleep -Seconds 3 }
if (!(Test-Booted $dev)) {
  Step "port not ready, fallback scan"
  foreach ($p in @(16384, 16416, 16448, 16480, 16512, 16385)) {
    $try = "127.0.0.1:$p"
    & $Adb connect $try 2>$null | Out-Null
    if (Test-Booted $try) { $dev = $try; break }
  }
}
if (!(Test-Booted $dev)) { throw "emulator adb not ready; open manually and rerun" }
Step "emulator ready ($dev)"

# 3) root check (required by project rule)
$root = (& $Adb -s $dev shell su 0 id 2>$null | Out-String).Trim()
Write-Host "root check: $root"
if ($root -notmatch "uid=0") { Write-Host "WARN: su 0 failed; emulator may not be rooted" -ForegroundColor Yellow }

# 4) keep TalkBack + Chinese TTS on (idempotent)
Step "enable TianTan screen reader + appletts TTS"
Step "ensure reader + TTS packages installed"
$apkDir = "E:\youxi\CVGAI\tools\mumu\apks"
$pkgs = (& $Adb -s $dev shell pm list packages) -join ""
if ($pkgs -notmatch "com\.android\.appletts") {
  $ttsApk = Join-Path $apkDir "appletts.apk"
  if (Test-Path $ttsApk) { Step "install appletts TTS"; & $Adb -s $dev install -r $ttsApk | Out-Null }
}
if ($pkgs -notmatch "com\.bjbyhd\.screenreader_huawei") {
  $readerApk = Join-Path $apkDir "tiantan-screenreader.apk"
  if (Test-Path $readerApk) { Step "install TianTan reader"; & $Adb -s $dev install -r $readerApk | Out-Null }
}
& $Adb -s $dev shell pm enable com.bjbyhd.screenreader_huawei | Out-Null
& $Adb -s $dev shell settings put secure enabled_accessibility_services com.bjbyhd.screenreader_huawei/com.bjbyhd.screenreader_huawei.ScreenReaderService | Out-Null
& $Adb -s $dev shell settings put secure accessibility_enabled 1 | Out-Null
& $Adb -s $dev shell settings put secure tts_default_synth com.android.appletts | Out-Null
& $Adb -s $dev shell settings put secure enabled_tts_providers com.android.appletts | Out-Null
& $Adb -s $dev shell "cmd media_session volume --stream 3 --set 100" 2>$null | Out-Null
& $Adb -s $dev shell settings put secure tts_default_rate 100 | Out-Null
& $Adb -s $dev shell settings put secure tts_default_pitch 100 | Out-Null

# 5) install / launch
if (!(Test-Path $Apk)) { throw "APK not found: $Apk  (build first: mebat\2_compile_apk.bat)" }
if ($Install) {
  Step "uninstall old + install new APK"
  & $Adb -s $dev uninstall $Package 2>$null | Out-Null
}
$listed = (& $Adb -s $dev shell pm list packages $Package) -join ""
if ($Install -or ($listed -notmatch [regex]::Escape($Package))) {
  Step "install $Apk"
  & $Adb -s $dev install -r $Apk | Out-Null
  if ($LASTEXITCODE -ne 0) { throw "install failed: $Apk" }
}

Step "launch app"
& $Adb -s $dev shell am force-stop $Package | Out-Null
& $Adb -s $dev shell am start -n $Activity | Out-Null
Start-Sleep -Seconds 2
if ($hasCli) { & $MumuCli control --vmindex $VmIndex show_window 2>$null | Out-Null }

# 6) optional screen mirror
if ($Scrcpy) {
  $scr = "E:\adb\scrcpy\scrcpy-win64-v5.0.1\scrcpy.exe"
  if (Test-Path $scr) {
    Step "start scrcpy mirror"
    Start-Process -FilePath $scr -ArgumentList @("-s", $dev, "--window-title", "CVGAI") | Out-Null
  }
}

Write-Host ""
Write-Host "OK. device=$dev package=$Package" -ForegroundColor Green
Write-Host "TianTan reader bound + appletts TTS on. Verify speech: tools\talkback\verify_voice.py --serial $dev"
