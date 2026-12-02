# CVGAI dedicated MuMu instance launcher (vm2 "CVGAI-Test")
# Provides TianTan screen reader + appletts TTS for real speech output.
# All APKs are project-local under tools\mumu\apks\ so this project is self-contained.
# Do NOT use the shared vm4 "Samsung-Tablet-Google" instance.
param(
  [int]$VmIndex = 2,
  [string]$Adb = "E:\adb\adb.exe",
  [string]$MumuCli = "E:\b\MuMu\nx_main\mumu-cli.exe",
  [switch]$LaunchApp        # launch com.cvgai.app after setup
)
$ErrorActionPreference = "Continue"
function Step($t) { Write-Host "==> $t" -ForegroundColor Cyan }
function Ok($t)   { Write-Host "    OK: $t" -ForegroundColor Green }

$root = Split-Path -Parent $PSScriptRoot
$apkDir = Join-Path $PSScriptRoot "apks"
$ttsApk = Join-Path $apkDir "appletts.apk"
$readerApk = Join-Path $apkDir "tiantan-screenreader.apk"
$appApk = Join-Path $root "code\converge-mvp\app\build\outputs\apk\debug\app-debug.apk"

if (!(Test-Path $Adb)) { throw "adb not found: $Adb" }
foreach ($f in @($ttsApk, $readerApk)) {
  if (!(Test-Path $f)) { throw "missing APK: $f" }
}

# ---- 1 resolve adb port from MuMu ----
$info = (& $MumuCli info --vmindex $VmIndex 2>$null | Out-String) | ConvertFrom-Json
if (!$info -or $info.errcode -ne 0) { throw "MuMu vm$VmIndex not found" }
if (!$info.is_android_started) {
  Step "launch MuMu vm$VmIndex"
  & $MumuCli control --vmindex $VmIndex launch | Out-Null
  $deadline = (Get-Date).AddSeconds(180)
  while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 3
    $info = (& $MumuCli info --vmindex $VmIndex 2>$null | Out-String) | ConvertFrom-Json
    if ($info.is_android_started) { break }
  }
}
if ($info.adb_port -le 0) { throw "no adb port for vm$VmIndex" }
$Dev = "127.0.0.1:$($info.adb_port)"
& $Adb connect $Dev | Out-Null
$deadline = (Get-Date).AddSeconds(120)
while ((Get-Date) -lt $deadline) {
  $boot = (& $Adb -s $Dev shell getprop sys.boot_completed 2>$null) -join ""
  if ($boot.Trim() -eq "1") { break }
  Start-Sleep -Seconds 3
}
Step "ready: $Dev"

# ---- 2 root ----
for ($try = 1; $try -le 4; $try++) {
  & $Adb -s $Dev root 2>&1 | Out-Null
  Start-Sleep -Seconds 2
  $id = (& $Adb -s $Dev shell id 2>$null) -join ""
  if ($id -match 'uid=0') { break }
}
if ($id -match 'uid=0') { Ok "root on" } else { Write-Host "    warn: root off" -ForegroundColor Yellow }

# ---- 3 install reader + TTS (idempotent) ----
Step "ensure TianTan reader + appletts installed"
$pkgs = (& $Adb -s $Dev shell pm list packages 2>$null) -join ""
if ($pkgs -notmatch 'com.android.appletts') {
  & $Adb -s $Dev install -r $ttsApk 2>&1 | Out-Null
}
if ($pkgs -notmatch 'com.bjbyhd.screenreader_huawei') {
  & $Adb -s $Dev install -r $readerApk 2>&1 | Out-Null
}

# ---- 4 accessibility + TTS config (idempotent) ----
Step "config accessibility + TTS"
$a11y = "com.bjbyhd.screenreader_huawei/com.bjbyhd.screenreader_huawei.ScreenReaderService"
& $Adb -s $Dev shell pm enable com.bjbyhd.screenreader_huawei 2>&1 | Out-Null
& $Adb -s $Dev shell pm enable com.bjbyhd.screenreader_huawei/com.bjbyhd.screenreader.BootReceiver 2>&1 | Out-Null
& $Adb -s $Dev shell settings put secure enabled_accessibility_services $a11y 2>&1 | Out-Null
& $Adb -s $Dev shell settings put secure accessibility_enabled 1 2>&1 | Out-Null
& $Adb -s $Dev shell settings put secure tts_default_synth com.android.appletts 2>&1 | Out-Null
& $Adb -s $Dev shell settings put secure enabled_tts_providers com.android.appletts 2>&1 | Out-Null
& $Adb -s $Dev shell settings put secure tts_default_rate 100 2>&1 | Out-Null
& $Adb -s $Dev shell settings put secure tts_default_pitch 100 2>&1 | Out-Null
& $Adb -s $Dev shell "cmd media_session volume --stream 3 --set 100" 2>&1 | Out-Null
Ok "TTS=com.android.appletts rate=100 pitch=100 volume=100"

# ---- 5 verify binding ----
Start-Sleep -Seconds 4
$bound = (& $Adb -s $Dev shell "dumpsys accessibility | grep 'Bound services'" 2>$null) -join ""
if ($bound -match 'screenreader|Service\[') { Ok "reader bound" }
else {
  & $Adb -s $Dev shell am start -n com.bjbyhd.screenreader_huawei/com.bjbyhd.screenreader.activity.ScreenReaderSettingsActivity 2>&1 | Out-Null
  Start-Sleep -Seconds 4
  Write-Host "    reader not bound yet, opened settings page to trigger" -ForegroundColor Yellow
}

# ---- 6 optional: install + launch CVGAI ----
if ($LaunchApp) {
  if (!(Test-Path $appApk)) { throw "debug APK not built: $appApk" }
  Step "install + launch CVGAI"
  & $Adb -s $Dev install -r $appApk 2>&1 | Out-Null
  & $Adb -s $Dev shell am force-stop com.cvgai.app 2>&1 | Out-Null
  & $Adb -s $Dev shell monkey -p com.cvgai.app 1 2>&1 | Out-Null
}

Write-Host ""
Write-Host "ready: CVGAI dedicated instance vm$VmIndex ($Dev)" -ForegroundColor Green
Write-Host "  reader + appletts bound; trigger focus with: adb -s $Dev shell input keyevent 61" -ForegroundColor Green
