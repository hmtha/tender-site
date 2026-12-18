@echo off
REM ===========================================================================
REM  Tender Site - reset runtime data (database + uploaded files)
REM
REM  IMPORTANT: keep this file ASCII-only (see start.bat for the reason).
REM  Chinese prompts live in reset-data.ps1 (UTF-8 with BOM).
REM ===========================================================================

setlocal
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0reset-data.ps1"
set "EXITCODE=%ERRORLEVEL%"

echo.
echo ---------------------------------------------------------------
echo  Done. Press any key to close this window...
echo ---------------------------------------------------------------
pause >nul
endlocal
exit /b %EXITCODE%
