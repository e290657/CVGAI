@echo off
chcp 936 >nul
echo [CVGAI] 安装已构建的 APK 到模拟器（不重新编译）
pwsh -NoProfile -ExecutionPolicy Bypass -File "E:\youxi\CVGAI\mebat\open-cvgai-mumu.ps1"
echo.
pause