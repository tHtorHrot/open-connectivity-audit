@echo off
setlocal
cd /d "%~dp0"
set "SDK=%LOCALAPPDATA%\Android\Sdk"
if exist "%SDK%\platform-tools" goto found
if defined ANDROID_HOME if exist "%ANDROID_HOME%\platform-tools" set "SDK=%ANDROID_HOME%" & goto found
if defined ANDROID_SDK_ROOT if exist "%ANDROID_SDK_ROOT%\platform-tools" set "SDK=%ANDROID_SDK_ROOT%" & goto found

echo Android SDK tidak ditemukan.
echo Buka Android Studio ^> SDK Manager lalu salin Android SDK Location.
pause
exit /b 1

:found
set "ESCAPED=%SDK:\=\\%"
> local.properties echo sdk.dir=%ESCAPED%
echo local.properties dibuat: %SDK%
pause
