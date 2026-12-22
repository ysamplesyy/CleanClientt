@echo off
setlocal
cd /d "%~dp0"

set "GRADLE_VERSION=9.2.1"
set "GRADLE_HOME=%CD%\.gradle\gradle-%GRADLE_VERSION%"
set "GRADLE_EXE=%GRADLE_HOME%\bin\gradle.bat"

where java >nul 2>nul
if errorlevel 1 (
    echo ERROR: Java was not found. Install a Java 21 JDK and try again.
    pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "$v = (java -XshowSettings:properties -version 2>&1 | Select-String 'java.specification.version').ToString(); if ($v -notmatch '21') { Write-Host 'ERROR: Java 21 is required.'; Write-Host $v; exit 1 }"
if errorlevel 1 (
    echo ERROR: This project requires Java 21. Install/select a Java 21 JDK and try again.
    pause
    exit /b 1
)

if not exist "%GRADLE_EXE%" (
    echo Gradle %GRADLE_VERSION% is missing. Downloading it now...
    powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $null = New-Item -ItemType Directory -Force -Path '.gradle'; Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip' -OutFile '.gradle\gradle-%GRADLE_VERSION%-bin.zip'; Expand-Archive -LiteralPath '.gradle\gradle-%GRADLE_VERSION%-bin.zip' -DestinationPath '.gradle' -Force; Remove-Item -LiteralPath '.gradle\gradle-%GRADLE_VERSION%-bin.zip' -Force"
    if errorlevel 1 (
        echo ERROR: Gradle download failed. Check your internet connection and try again.
        pause
        exit /b 1
    )
)

echo Building CleanClient. The first build also downloads Minecraft/Fabric dependencies...
call "%GRADLE_EXE%" --no-daemon build
if errorlevel 1 (
    echo.
    echo BUILD FAILED. Copy the complete error output so it can be fixed.
    pause
    exit /b 1
)

echo.
echo BUILD SUCCESSFUL.
echo Your JAR should be in: %CD%\build\libs\
pause
