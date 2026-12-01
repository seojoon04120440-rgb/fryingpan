@echo off
cd /d "%~dp0"
echo ============================================
echo   Frying Pan Mod - build
echo ============================================
java -version
if errorlevel 1 goto nojava
echo.
echo Building... The first run can take 5-15 minutes.
echo Please do not close this window.
call gradlew.bat build > build-log.txt 2>&1
if errorlevel 1 goto failed
if not exist DONE mkdir DONE
copy /y "build\libs\fryingpan-1.20.0.jar" "DONE\" >nul
if errorlevel 1 goto failed
echo.
echo SUCCESS! Your mod is in the DONE folder.
explorer "%~dp0DONE"
pause
exit /b 0

:nojava
echo.
echo Java was not found. Install JDK 25 from https://adoptium.net
echo then run this file again.
pause
exit /b 1

:failed
echo.
echo BUILD FAILED. Send the contents of build-log.txt to Claude.
start notepad "%~dp0build-log.txt"
pause
exit /b 1
