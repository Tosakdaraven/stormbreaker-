@echo off
cd /d "%~dp0"
call gradlew.bat build
echo.
echo Se apareceu BUILD SUCCESSFUL, o mod esta em build\libs
pause
