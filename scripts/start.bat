@echo off
REM ===========================================================================
REM  Tender Site - Windows launcher
REM
REM  IMPORTANT: keep this file ASCII-only.
REM  cmd.exe parses .bat files using the ANSI code page, so non-ASCII text here
REM  becomes mojibake and can even swallow CRLF, breaking if/exit control flow.
REM  All Chinese messages live in start.ps1, which is saved as UTF-8 with BOM.
REM
REM  Usage:
REM      scripts\start.bat              (default port 8080)
REM      scripts\start.bat -Port 9090   (custom port)
REM ===========================================================================

setlocal
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0start.ps1" %*
set "EXITCODE=%ERRORLEVEL%"

echo.
echo ---------------------------------------------------------------
if not "%EXITCODE%"=="0" echo  The service exited with code %EXITCODE%.
if "%EXITCODE%"=="0" echo  The service has stopped.
echo  Press any key to close this window...
echo ---------------------------------------------------------------
pause >nul
endlocal
exit /b %EXITCODE%
