@echo off
setlocal
cd /d "%~dp0"

echo ============================================
echo  SettleCore - starting on Windows
echo ============================================
echo.

where java >nul 2>nul
if errorlevel 1 (
  echo Java was not found. Install JDK 21, then run this file again:
  echo   winget install --id EclipseAdoptium.Temurin.21.JDK -e
  echo.
  pause
  exit /b 1
)

where npm >nul 2>nul
if errorlevel 1 (
  echo Node.js / npm was not found. Install Node 20 or newer, then run this file again:
  echo   winget install --id OpenJS.NodeJS.LTS -e
  echo.
  pause
  exit /b 1
)

if not exist node_modules (
  echo Installing frontend dependencies - first run only...
  call npm install
  if errorlevel 1 goto :failed
)

echo Building the dashboard...
call npm run build
if errorlevel 1 goto :failed

if not exist backend\src\main\resources\static mkdir backend\src\main\resources\static
xcopy /E /I /Y /Q client\dist backend\src\main\resources\static >nul
if errorlevel 1 goto :failed

echo.
echo Starting SettleCore. The first run downloads Maven and the Java
echo dependencies, so it can take a few minutes.
echo.
echo When you see "Started SettleCoreApplication", open:
echo   http://localhost:4000
echo Login: demo@settlecore.dev / Demo@12345
echo.
echo Press Ctrl+C in this window to stop SettleCore.
echo.

cd backend
call mvnw.cmd spring-boot:run
exit /b %errorlevel%

:failed
echo.
echo Something above failed. Take a screenshot of the error and send it to Jimmy.
pause
exit /b 1
