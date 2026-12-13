@echo off
setlocal
REM ============================================================
REM  Jalankan MediCare Web
REM  Java & Maven diambil dari instalasi Apache NetBeans.
REM  Kalau lokasinya berbeda, ubah dua baris di bawah.
REM ============================================================
set "JAVA_HOME=D:\Users\T14S\Apache NetBeans\jdk"
set "MVN=D:\Users\T14S\Apache NetBeans\java\maven\bin\mvn.cmd"

if not exist "%MVN%" (
  echo [ERROR] Maven tidak ditemukan di: %MVN%
  echo Ubah variabel MVN di file run.bat.
  pause
  exit /b 1
)

REM Opsional: kunci path database lewat environment variable.
REM Tanpa baris ini, web memilih otomatis file medicare.db yang paling baru diubah.
REM set "MEDICARE_DB=D:\PBO\file pro\Medicare-main_update_v2\Medicare-main\medicare.db"

call "%MVN%" spring-boot:run
pause
