@echo off
setlocal
cd /d "%~dp0"

if not exist ".venv\Scripts\python.exe" (
  echo [1/3] Creating Python virtual environment...
  py -3 -m venv .venv 2>nul || python -m venv .venv
)

if not exist ".venv\.dependencies-installed" (
  echo [2/3] Installing dependencies. The first installation requires internet access...
  ".venv\Scripts\python.exe" -m pip install --upgrade pip
  ".venv\Scripts\python.exe" -m pip install -r requirements.txt
  if errorlevel 1 goto :error
  type nul > ".venv\.dependencies-installed"
)

echo [3/3] Starting dashboard...
echo.
echo Laptop: http://127.0.0.1:5000
echo Android phone: use the laptop IPv4 address on the same LAN or hotspot.
echo.
ipconfig | findstr /C:"IPv4 Address" /C:"Alamat IPv4"
echo.
".venv\Scripts\python.exe" app.py --host 0.0.0.0 --port 5000
goto :eof

:error
echo.
echo Dependency installation failed. Check Python and the internet connection.
pause
exit /b 1
