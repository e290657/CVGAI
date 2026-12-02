@echo off
chcp 936 >nul
echo [CVGAI] 启动 MuMu 模拟器 + 开启 TalkBack + 安装并启动 APP
pwsh -NoProfile -ExecutionPolicy Bypass -File "E:\youxi\CVGAI\mebat\open-cvgai-mumu.ps1" -Install
echo.
pause