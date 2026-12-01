@echo off
setlocal EnableExtensions
title Gift Craft - APK Builder
cd /d "%~dp0"

set "TOOLS=%~dp0.tools"
set "JDK=%TOOLS%\jdk17"
set "SDK=%TOOLS%\android-sdk"
set "GRADLE=%TOOLS%\gradle-8.5"
set "GRADLE_USER_HOME=%TOOLS%\gradle-home"

echo.
echo  ===============================================
echo    Gift Craft - one-click APK builder
echo    (no Android Studio needed)
echo  ===============================================
echo.
echo  First run downloads roughly 1 GB into the .tools folder.
echo  Later runs only take a minute or two.
echo.

where curl >nul 2>&1
if errorlevel 1 goto nocurl
where tar >nul 2>&1
if errorlevel 1 goto nocurl

if not exist "%TOOLS%" mkdir "%TOOLS%"

rem ---------------------------------------------------------- 1) JDK 17
if exist "%JDK%\bin\java.exe" goto have_jdk
echo [1/5] Downloading JDK 17 ...
curl -L --fail -o "%TOOLS%\jdk.zip" "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse"
if errorlevel 1 goto fail
echo       Unpacking JDK ...
if exist "%TOOLS%\jdk_tmp" rmdir /s /q "%TOOLS%\jdk_tmp"
mkdir "%TOOLS%\jdk_tmp"
tar -xf "%TOOLS%\jdk.zip" -C "%TOOLS%\jdk_tmp"
if errorlevel 1 goto fail
for /d %%D in ("%TOOLS%\jdk_tmp\*") do move "%%D" "%JDK%" >nul
rmdir /s /q "%TOOLS%\jdk_tmp"
del "%TOOLS%\jdk.zip"
if not exist "%JDK%\bin\java.exe" goto fail
:have_jdk
echo [1/5] JDK ready.

set "JAVA_HOME=%JDK%"
set "ANDROID_HOME=%SDK%"
set "ANDROID_SDK_ROOT=%SDK%"
set "PATH=%JDK%\bin;%PATH%"

rem ------------------------------------------- 2) Android command-line tools
if exist "%SDK%\cmdline-tools\latest\bin\sdkmanager.bat" goto have_cmd
echo [2/5] Downloading Android command-line tools ...
curl -L --fail -o "%TOOLS%\cmdline.zip" "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip"
if errorlevel 1 goto fail
if exist "%TOOLS%\cmd_tmp" rmdir /s /q "%TOOLS%\cmd_tmp"
mkdir "%TOOLS%\cmd_tmp"
tar -xf "%TOOLS%\cmdline.zip" -C "%TOOLS%\cmd_tmp"
if errorlevel 1 goto fail
if not exist "%SDK%\cmdline-tools" mkdir "%SDK%\cmdline-tools"
move "%TOOLS%\cmd_tmp\cmdline-tools" "%SDK%\cmdline-tools\latest" >nul
rmdir /s /q "%TOOLS%\cmd_tmp"
del "%TOOLS%\cmdline.zip"
if not exist "%SDK%\cmdline-tools\latest\bin\sdkmanager.bat" goto fail
:have_cmd
echo [2/5] Command-line tools ready.

rem ---------------------------------------- 3) SDK platform + build-tools
if exist "%SDK%\platforms\android-34" if exist "%SDK%\build-tools\34.0.0" goto have_pkgs
echo [3/5] Installing Android SDK packages (this takes a while) ...
(for /l %%i in (1,1,60) do @echo y)> "%TOOLS%\yes.txt"
call "%SDK%\cmdline-tools\latest\bin\sdkmanager.bat" --sdk_root="%SDK%" "platform-tools" "platforms;android-34" "build-tools;34.0.0" < "%TOOLS%\yes.txt"
if errorlevel 1 goto fail
:have_pkgs
echo [3/5] SDK packages ready.

rem ------------------------------------------------------------ 4) Gradle
if exist "%GRADLE%\bin\gradle.bat" goto have_gradle
echo [4/5] Downloading Gradle 8.5 ...
curl -L --fail -o "%TOOLS%\gradle.zip" "https://services.gradle.org/distributions/gradle-8.5-bin.zip"
if errorlevel 1 goto fail
tar -xf "%TOOLS%\gradle.zip" -C "%TOOLS%"
if errorlevel 1 goto fail
del "%TOOLS%\gradle.zip"
if not exist "%GRADLE%\bin\gradle.bat" goto fail
:have_gradle
echo [4/5] Gradle ready.

rem ------------------------------------------------------------- 5) Build
echo [5/5] Building Gift Craft APK ...
call "%GRADLE%\bin\gradle.bat" assembleDebug --no-daemon --console=plain
if errorlevel 1 goto fail

if not exist "app\build\outputs\apk\debug\app-debug.apk" goto fail
copy /y "app\build\outputs\apk\debug\app-debug.apk" "%~dp0GiftCraft.apk" >nul

echo.
echo  ===============================================
echo    SUCCESS!  Your APK is here:
echo    %~dp0GiftCraft.apk
echo  ===============================================
echo.
echo  Copy it to your phone and tap it to install
echo  (allow "install unknown apps" if Android asks).
echo.
pause
exit /b 0

:nocurl
echo  This script needs curl and tar (built into Windows 10 / 11).
goto fail

:fail
echo.
echo  *** Build failed. Scroll up to see the error. ***
echo  If a download failed, check your internet and run build.bat again;
echo  finished steps are skipped automatically.
echo.
pause
exit /b 1
