@echo off
chcp 65001 >nul
setlocal EnableExtensions

cd /d "%~dp0"

if not exist "gradlew.bat" (
    echo [ОШИБКА] Положи этот .bat файл в корень папки проекта ^(рядом с gradlew.bat^) и запусти снова.
    echo Сейчас скрипт лежит в: %CD%
    pause
    exit /b 1
)

call :find_adb
call :find_python

:menu
cls
echo ============================================================
echo   Pawchan: проверка и тестирование armeabi-v7a ^(ARM 32-bit^)
echo ============================================================
echo Папка проекта: %CD%
if defined ADB_EXE (
    echo ADB: %ADB_EXE%
) else (
    echo ADB: НЕ НАЙДЕН ^(укажи ANDROID_HOME или sdk.dir в local.properties^)
)

if exist "video-ffmpeg\src\main\jniLibs\armeabi-v7a\libmpv.so" (
    echo Проект: armeabi-v7a УЖЕ добавлен в проект
    set "HAS_V7_IN_PROJECT=1"
) else (
    echo Проект: armeabi-v7a ещё НЕ добавлен ^(сейчас только arm64-v8a^)
    set "HAS_V7_IN_PROJECT=0"
)

echo ------------------------------------------------------------
call :check_phone
echo ------------------------------------------------------------
echo.
echo   [1] Обновить проверку телефона
echo   [2] Добавить поддержку armeabi-v7a в проект ^(import_mpv_libraries.py^)
echo   [3] Собрать и установить 32-bit Debug APK на телефон
echo   [4] Прогнать все тесты на телефоне в режиме armeabi-v7a
echo   [0] Выход
echo.
set "CHOICE="
set /p "CHOICE=Выбери пункт и нажми Enter: "

if "%CHOICE%"=="1" goto menu
if "%CHOICE%"=="2" goto do_import
if "%CHOICE%"=="3" goto do_install
if "%CHOICE%"=="4" goto do_tests
if "%CHOICE%"=="0" exit /b 0
goto menu

:do_import
echo.
if not defined PYTHON_CMD (
    echo [ОШИБКА] Python не найден. Установи Python 3 и добавь его в PATH.
    pause
    goto menu
)
echo Запускаю %PYTHON_CMD% -B scripts\import_mpv_libraries.py ...
echo ^(нужен интернет и установленный Android NDK^)
echo.
%PYTHON_CMD% -B scripts\import_mpv_libraries.py
echo.
if errorlevel 1 (
    echo [ОШИБКА] Импорт не завершился. Смотри сообщение выше.
) else (
    echo [ГОТОВО] armeabi-v7a добавлен в проект.
)
pause
goto menu

:do_install
echo.
if "%HAS_V7_IN_PROJECT%"=="0" (
    echo [ОШИБКА] Сначала выполни пункт [2], чтобы добавить armeabi-v7a в проект.
    pause
    goto menu
)
if not defined ADB_EXE (
    echo [ОШИБКА] ADB не найден.
    pause
    goto menu
)
if "%PHONE_HAS_V7%"=="0" (
    echo [ОШИБКА] Телефон не подключён или не поддерживает armeabi-v7a.
    pause
    goto menu
)
echo Собираю Debug APK только с armeabi-v7a...
call gradlew.bat :app:assembleDebug -Ppawchan.videoAbis=armeabi-v7a --warning-mode=fail
if errorlevel 1 (
    echo [ОШИБКА] Сборка не удалась.
    pause
    goto menu
)
set "APK_PATH=app\build\outputs\apk\debug\app-debug.apk"
if not exist "%APK_PATH%" (
    echo [ОШИБКА] Не найден собранный APK: %APK_PATH%
    pause
    goto menu
)
echo.
echo Устанавливаю на телефон...
adb install -r "%APK_PATH%"
if errorlevel 1 (
    echo [ОШИБКА] Не удалось установить APK. Если до этого стоял Debug с другой подписью, удали его с телефона и повтори.
    pause
    goto menu
)
echo.
echo Проверяю, в каком ABI установился Pawchan Debug:
adb shell dumpsys package com.solthariel.pawchan.debug | findstr /i "primaryCpuAbi"
echo.
echo [ГОТОВО] Если выше primaryCpuAbi=armeabi-v7a — на телефоне стоит 32-bit сборка.
pause
goto menu

:do_tests
echo.
if "%HAS_V7_IN_PROJECT%"=="0" (
    echo [ОШИБКА] Сначала выполни пункт [2], чтобы добавить armeabi-v7a в проект.
    pause
    goto menu
)
if "%PHONE_HAS_V7%"=="0" (
    echo [ОШИБКА] Телефон не подключён или не поддерживает armeabi-v7a.
    pause
    goto menu
)
echo Запускаю все instrumented-тесты на телефоне с -Ppawchan.videoAbis=armeabi-v7a ...
echo ^(экран телефона лучше держать разблокированным^)
echo.
set "SMOKE_MARKER=%TEMP%\pawchan-armv7-smoke-%RANDOM%.marker"
type nul > "%SMOKE_MARKER%"
call gradlew.bat ^
    :app:connectedDebugAndroidTest ^
    :data:database:connectedDebugAndroidTest ^
    :update:connectedDebugAndroidTest ^
    :core:ui:connectedDebugAndroidTest ^
    :core:media:connectedDebugAndroidTest ^
    :feature:composer:connectedDebugAndroidTest ^
    :feature:thread:connectedDebugAndroidTest ^
    :feature:applock:connectedDebugAndroidTest ^
    -Ppawchan.videoAbis=armeabi-v7a ^
    -Pandroid.testInstrumentationRunnerArguments.timeout_msec=180000 ^
    --stacktrace --warning-mode=fail --continue
set "TEST_EXIT=%ERRORLEVEL%"

if not "%TEST_EXIT%"=="0" goto after_verify
if not defined PYTHON_CMD goto after_verify
%PYTHON_CMD% -B scripts\verify_smoke_reports.py --root "%CD%" --marker "%SMOKE_MARKER%"
if errorlevel 1 set "TEST_EXIT=1"

:after_verify
del /f /q "%SMOKE_MARKER%" >nul 2>&1

echo.
if "%TEST_EXIT%"=="0" (
    echo [PASS] Все тесты на телефоне под armeabi-v7a прошли!
) else (
    echo [FAIL] Есть ошибки в тестах ^(код %TEST_EXIT%^). Смотри вывод выше.
)
pause
goto menu

:check_phone
set "PHONE_HAS_V7=0"
if not defined ADB_EXE (
    echo Телефон: нельзя проверить без ADB.
    exit /b 0
)
set "DEV_STATE="
for /f "delims=" %%S in ('adb get-state 2^>nul') do set "DEV_STATE=%%S"
if /i not "%DEV_STATE%"=="device" (
    echo Телефон: НЕ ПОДКЛЮЧЁН ^(включи отладку по USB и разреши ПК на экране телефона^)
    exit /b 0
)
set "PHONE_MODEL="
set "PHONE_ANDROID="
set "PHONE_ABIS="
for /f "delims=" %%M in ('adb shell getprop ro.product.model 2^>nul') do set "PHONE_MODEL=%%M"
for /f "delims=" %%A in ('adb shell getprop ro.build.version.release 2^>nul') do set "PHONE_ANDROID=%%A"
for /f "delims=" %%B in ('adb shell getprop ro.product.cpu.abilist 2^>nul') do set "PHONE_ABIS=%%B"

echo Телефон: %PHONE_MODEL% ^(Android %PHONE_ANDROID%^)
echo Поддерживаемые ABI: %PHONE_ABIS%

echo(%PHONE_ABIS%| findstr /i "armeabi-v7a" >nul
if errorlevel 1 (
    echo Вердикт: [НЕТ] Телефон НЕ поддерживает armeabi-v7a ^(только 64-bit^). Нужен эмулятор.
    set "PHONE_HAS_V7=0"
) else (
    echo Вердикт: [ДА] Телефон ПОДДЕРЖИВАЕТ armeabi-v7a — можно тестить на нём!
    set "PHONE_HAS_V7=1"
)
exit /b 0

:find_adb
set "ADB_EXE="
for /f "delims=" %%P in ('where adb 2^>nul') do (
    if not defined ADB_EXE set "ADB_EXE=%%P"
)
if defined ADB_EXE goto add_adb_path

if exist "local.properties" (
    for /f "usebackq tokens=1,* delims==" %%K in ("local.properties") do (
        if /i "%%K"=="sdk.dir" call :try_sdk_prop "%%L"
    )
)
if defined ADB_EXE goto add_adb_path

if defined ANDROID_HOME if exist "%ANDROID_HOME%\platform-tools\adb.exe" (
    set "ADB_EXE=%ANDROID_HOME%\platform-tools\adb.exe"
    goto add_adb_path
)
if defined ANDROID_SDK_ROOT if exist "%ANDROID_SDK_ROOT%\platform-tools\adb.exe" (
    set "ADB_EXE=%ANDROID_SDK_ROOT%\platform-tools\adb.exe"
    goto add_adb_path
)
if exist "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" (
    set "ADB_EXE=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
    goto add_adb_path
)
exit /b 0

:add_adb_path
for %%I in ("%ADB_EXE%") do set "PATH=%%~dpI;%PATH%"
exit /b 0

:try_sdk_prop
set "RAW_SDK=%~1"
set "RAW_SDK=%RAW_SDK:\:=:%"
set "RAW_SDK=%RAW_SDK:\\=\%"
if exist "%RAW_SDK%\platform-tools\adb.exe" set "ADB_EXE=%RAW_SDK%\platform-tools\adb.exe"
exit /b 0

:find_python
set "PYTHON_CMD="
where python >nul 2>&1
if not errorlevel 1 (
    set "PYTHON_CMD=python"
    exit /b 0
)
where py >nul 2>&1
if not errorlevel 1 (
    set "PYTHON_CMD=py -3"
    exit /b 0
)
exit /b 0
