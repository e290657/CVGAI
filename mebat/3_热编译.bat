@echo off
chcp 936 >nul
echo [CVGAI] 热编译监控（源码一变：编译-装包-启动）
E:\py\python.exe E:\b\apk-hotbuild\hotbuild.py watch --config E:\youxi\CVGAI\06_代码库\hotbuild\config.json
pause