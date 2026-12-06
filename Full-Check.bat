@echo off
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "scripts\full-check.ps1"
if errorlevel 1 (
    echo.
    echo FULL CHECK: FAILED. Scroll up to see which step failed.
) else (
    echo.
    echo FULL CHECK: PASSED.
)
echo Reports of this run: check-reports folder in the project.
pause
