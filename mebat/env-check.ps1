# CVGAI environment self-check (read-only). Prints real command output; never fakes results.
$ErrorActionPreference = "Continue"
$out = @()
function Line($k, $v) { $script:out += ("{0,-18}{1}" -f $k, $v); Write-Host ("{0,-18}{1}" -f $k, $v) }

Write-Host "==== CVGAI env check ====" -ForegroundColor Cyan

Line "Windows" ((Get-CimInstance Win32_OperatingSystem).Caption + " " + [System.Environment]::OSVersion.Version)
Line "CPU" ((Get-CimInstance Win32_Processor | Select-Object -First 1).Name)
Line "RAM_GB" ([math]::Round((Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory / 1GB, 1))
Line "Elevated" (([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator))
Line "E_free_GB" ([math]::Round((Get-PSDrive E).Free / 1GB, 1))

$jdk = "E:\androidsdk\jdk-17.0.20.1+1\bin\java.exe"
Line "JDK17" $(if (Test-Path $jdk) { (& $jdk -version 2>&1 | Select-Object -First 1) } else { "MISSING" })

Line "SDK_platforms" ((Get-ChildItem "E:\androidsdk\platforms" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Name) -join ", ")
Line "SDK_build_tools" ((Get-ChildItem "E:\androidsdk\build-tools" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Name) -join ", ")
Line "SDK_ndk" ((Get-ChildItem "E:\androidsdk\ndk" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Name) -join ", ")
$adb = "E:\B\MuMu\nx_main\adb.exe"
Line "ADB" $(if (Test-Path $adb) { (& $adb version 2>&1 | Select-Object -First 1) } else { "MISSING" })
Line "Git" $(if (Test-Path "C:\Program Files\Git\cmd\git.exe") { (& "C:\Program Files\Git\cmd\git.exe" --version 2>&1) } else { "MISSING" })

$gradle = "E:\youxi\CVGAI\06_代码库\tools\gradle-8.13\bin\gradle.bat"
if (Test-Path $gradle) {
  $env:JAVA_HOME = "E:\androidsdk\jdk-17.0.20.1+1"
  Line "Gradle_local" ((& $gradle --version 2>&1 | Select-String "Gradle " | Select-Object -First 1).Line)
} else { Line "Gradle_local" "MISSING" }

$zip = "E:\youxi\CVGAI\DOWNLOAD\android-studio-rabbit2-patch3-windows.zip"
Line "Studio_zip" $(if (Test-Path $zip) { [string][math]::Round((Get-Item $zip).Length / 1MB, 1) + " MB" } else { "NOT DOWNLOADED" })
Line "Studio_dir" $(if (Test-Path "E:\installapp\AndroidStudio\bin\studio64.exe") { "E:\installapp\AndroidStudio" } else { "NOT INSTALLED" })

$mumu = "E:\B\MuMu\nx_main\mumu-cli.exe"
Line "MuMu_cli" $(if (Test-Path $mumu) { ((& $mumu version 2>&1 | Out-String).Trim()) } else { "MISSING" })
Line "MuMu_vm2" $(if (Test-Path $mumu) { $j = (& $mumu info --vmindex 2 2>&1 | Out-String) | ConvertFrom-Json; "name=" + $j.name + " started=" + $j.is_android_started } else { "MISSING" })
if (Test-Path $adb) { Line "adb_devices" ((& $adb devices 2>&1 | Select-Object -Skip 1 | Where-Object { $_ -match "device" } | ForEach-Object { ($_ -split "`t")[0] }) -join ", ") }

$proj = "E:\youxi\CVGAI\code\converge-mvp"
Line "Project" $(if (Test-Path "$proj\settings.gradle.kts") { $proj } else { "MISSING" })
$apk = "$proj\app\build\outputs\apk\debug\app-debug.apk"
Line "APK" $(if (Test-Path $apk) { $apk + "  " + [math]::Round((Get-Item $apk).Length / 1KB, 0) + " KB" } else { "NOT BUILT" })

# device-side facts (only if the emulator adb is reachable)
$dev = "127.0.0.1:16448"
if (Test-Path $adb) {
  $booted = ((& $adb -s $dev shell getprop sys.boot_completed 2>$null | Out-String).Trim())
  if ($booted -eq "1") {
    Line "Emu_root" ((& $adb -s $dev shell "su 0 id" 2>$null | Out-String).Trim())
    Line "TalkBack" ((& $adb -s $dev shell pm list packages com.google.android.marvin.talkback 2>$null | Out-String).Trim())
    Line "A11y_enabled" ((& $adb -s $dev shell settings get secure enabled_accessibility_services 2>$null | Out-String).Trim())
    Line "App_installed" ((& $adb -s $dev shell pm list packages com.cvgai.app 2>$null | Out-String).Trim())
  } else {
    Line "Emu_root" "emulator not booted ($dev)"
  }
}

$dst = "E:\youxi\CVGAI\05_工具索引\环境自检输出.txt"
$out | Set-Content -LiteralPath $dst -Encoding UTF8
Write-Host ""
Write-Host "saved: $dst" -ForegroundColor Green
