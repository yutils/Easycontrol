@echo off
cd /d "%~dp0"

call ".\easycontrol\gradlew.bat" --no-daemon assembleDebug -p easycontrol
if errorlevel 1 goto failed

set "APK_DIR=%~dp0easycontrol\app\build\outputs\apk\debug"
echo.
echo ========================================
echo [OK] Build succeeded.
echo APK folder:
echo   %APK_DIR%
echo.
echo APK file:
if not exist "%APK_DIR%\*.apk" goto noapk
for %%f in ("%APK_DIR%\*.apk") do echo   %%~ff
goto end

:noapk
echo   No APK found.
goto end

:failed
echo.
echo ========================================
echo [FAILED] Build failed. See the log above.
echo ========================================

:end
echo.
echo Press any key to exit...
pause >nul
