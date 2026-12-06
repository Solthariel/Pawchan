@echo off
chcp 65001 >nul
setlocal EnableExtensions
cd /d "%~dp0"

echo ============================================================
echo Pawchan: очистка проекта и упаковка в zip для проверки
echo ============================================================
echo Папка проекта: %CD%
echo.

if not exist "settings.gradle.kts" (
    echo [ОШИБКА] Здесь нет settings.gradle.kts. Положи этот батник в корень проекта.
    pause
    exit /b 1
)

echo Удаляю: build, .gradle, .kotlin, .cxx, .idea, __pycache__ ^(во всех подпапках^)
echo Не трогаю: исходники, jniLibs, local.properties, ключи.
echo.
choice /c YN /m "Продолжить"
if errorlevel 2 exit /b 0

for %%N in (build .gradle .kotlin .cxx .idea __pycache__) do (
    for /f "delims=" %%D in ('dir /s /b /ad "%%N" 2^>nul') do (
        if exist "%%D" (
            echo   удаляю %%D
            rd /s /q "%%D"
        )
    )
)

echo.
if exist "video-ffmpeg\src\main\jniLibs\armeabi-v7a\libmpv.so" (
    echo [OK] armeabi-v7a есть в video-ffmpeg\src\main\jniLibs
) else (
    echo [!] armeabi-v7a в jniLibs НЕТ - сначала пункт 2 в Pawchan-Armv7-Tool.bat
)

for %%I in ("%CD%") do set "FOLDER=%%~nxI"
set "ZIP=%CD%\..\%FOLDER%-clean.zip"
if exist "%ZIP%" del /q "%ZIP%"

echo.
echo Упаковываю в zip ^(без ключей и local.properties^)...
tar.exe -a -c -f "%ZIP%" --exclude=*.jks --exclude=*.keystore --exclude=*.p12.private --exclude=key.properties --exclude=keystore.properties --exclude=local.properties --exclude=.env --exclude=check-reports -C "%CD%\.." "%FOLDER%"
if errorlevel 1 (
    echo [ОШИБКА] Не удалось создать zip. Упакуй папку вручную.
    pause
    exit /b 1
)

for %%F in ("%ZIP%") do (
    echo.
    echo Готово: %%~fF
    echo Размер: %%~zF байт
)
echo Кидай этот zip.
echo.
pause
