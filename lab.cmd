@echo off
rem Lab wrapper for Windows (cmd and PowerShell). On macOS / Linux use ./lab.
setlocal
cd /d "%~dp0"
set PORT=%LAB_APP_PORT%
if "%PORT%"=="" set PORT=8080

if "%1"=="up" goto up
if "%1"=="seed" goto seed
if "%1"=="check" goto check
if "%1"=="down" goto down
if "%1"=="logs" goto logs
docker compose --profile tools run --rm lab %*
exit /b %errorlevel%

:up
docker compose up -d --wait db || exit /b 1
docker compose --profile tools build -q lab || exit /b 1
docker compose --profile tools run --rm lab reset || exit /b 1
call :restart || exit /b 1
echo Shop: http://localhost:%PORT%   Lab panel: http://localhost:%PORT%/lab
exit /b 0

:seed
docker compose up -d --wait db || exit /b 1
docker compose --profile tools build -q lab || exit /b 1
docker compose --profile tools run --rm lab %* || exit /b 1
call :restart
exit /b %errorlevel%

:check
docker compose --profile tools run --rm lab reset || exit /b 1
call :restart || exit /b 1
docker compose --profile tools run --rm lab %*
exit /b %errorlevel%

:down
docker compose down
exit /b %errorlevel%

:logs
docker compose logs -f app
exit /b %errorlevel%

:restart
docker compose up -d --build --force-recreate app || exit /b 1
docker compose --profile tools run --rm lab wait
exit /b %errorlevel%
