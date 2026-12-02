@echo off
chcp 936 >nul
set JAVA_HOME=E:\androidsdk\jdk-17.0.20.1+1
set PATH=%JAVA_HOME%\bin;%PATH%
cd /d E:\youxi\CVGAI\code\converge-mvp
call gradlew.bat assembleDebug
if errorlevel 1 (
  echo.
  echo [CVGAI] 构建失败，看日志 E:\youxi\CVGAI\06_代码库\build-m0.log
  pause
  exit /b 1
)
echo.
echo [CVGAI] 构建成功
echo APK: E:\youxi\CVGAI\code\converge-mvp\app\build\outputs\apk\debug\app-debug.apk
pause