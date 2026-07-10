@echo off
setlocal
cd /d "%~dp0"
if not defined JAVA_HOME if exist "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
if not exist local.properties call 01_SETUP_SDK.bat
call gradlew.bat :app:assembleDebug
if errorlevel 1 goto error
start "" "app\build\outputs\apk\debug"
exit /b 0
:error
echo Build gagal. Periksa JDK 17, Android SDK Platform 34, dan Build-Tools 34.
pause
exit /b 1
