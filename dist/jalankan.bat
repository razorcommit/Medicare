@echo off
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
    echo Java tidak ditemukan di PATH.
    echo Pasang JDK/JRE 17 atau lebih baru, lalu jalankan berkas ini lagi.
    pause
    exit /b 1
)

java -jar "medicare-1.0-SNAPSHOT.jar"
if errorlevel 1 (
    echo.
    echo Aplikasi berhenti dengan kode kesalahan %errorlevel%.
    pause
)
endlocal
