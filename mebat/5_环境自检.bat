@echo off
chcp 936 >nul
echo [CVGAI] 环境自检（JDK/SDK/Git/ADB/Gradle/模拟器）
pwsh -NoProfile -ExecutionPolicy Bypass -File "E:\youxi\CVGAI\mebat\env-check.ps1"
echo.
pause