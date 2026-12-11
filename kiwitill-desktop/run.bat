@echo off
REM KiwiTill desktop - compile and start (Windows). Needs Java 21 (JDK).
REM   run.bat          connect to the KiwiTill server (http://localhost:8080)
REM   run.bat --demo   offline demo with sample data
cd /d "%~dp0"
if not exist out mkdir out
dir /s /b src\main\java\*.java > sources.txt
javac -d out @sources.txt
if errorlevel 1 (
  echo.
  echo Compile failed. Check that "javac -version" shows Java 21.
  pause
  exit /b 1
)
del sources.txt
java -cp out nz.kiwitill.desktop.KiwiTillDesktop %*
