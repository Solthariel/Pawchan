@echo off
chcp 65001 >nul
set PYTHONUTF8=1
set PYTHONIOENCODING=utf-8
cd /d "%~dp0"
where python >nul 2>nul
if errorlevel 1 (
    echo Python 3 was not found in PATH. Install it and run this file again.
    pause
    exit /b 1
)
where git >nul 2>nul
if errorlevel 1 (
    echo Git was not found in PATH. Install it and run this file again.
    pause
    exit /b 1
)
python -B scripts\release_kit.py %*
if errorlevel 1 (
    echo.
    echo RELEASE: STOPPED. Read the message above.
) else (
    echo.
    echo RELEASE: DONE.
)
pause
