@echo off
rem Pengujian otomatis MEDICORE: compile lalu jalankan UjiOtomatis dengan database uji terpisah.
cd /d %~dp0
if not exist target\classes mkdir target\classes
if not exist target\test-classes mkdir target\test-classes
dir /s /b src\main\java\*.java > target\sources.txt
javac -encoding UTF-8 --release 17 -cp "lib\*" -d target\classes @target\sources.txt || exit /b 1
xcopy /e /i /y src\main\resources target\classes >nul
javac -encoding UTF-8 --release 17 -cp "target\classes;lib\*" -d target\test-classes src\test\java\com\medicare\UjiOtomatis.java || exit /b 1
set TMPDB=%TEMP%\medicore-uji-%RANDOM%
mkdir %TMPDB%
java -Dmedicore.db=%TMPDB%\uji.db -Dmedicore.data=%TMPDB%\uji.dat -cp "target\classes;target\test-classes;lib\*" com.medicare.UjiOtomatis
pause
