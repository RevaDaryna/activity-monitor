@echo off
rem Minimal Maven wrapper: downloads Apache Maven into %USERPROFILE%\.m2\wrapper on first run
rem and then runs it with the given arguments. No manual Maven installation is needed.
setlocal
set MAVEN_VERSION=3.9.11
set MAVEN_DIR=%USERPROFILE%\.m2\wrapper\apache-maven-%MAVEN_VERSION%

if not exist "%MAVEN_DIR%\bin\mvn.cmd" (
  echo Downloading Apache Maven %MAVEN_VERSION% ...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $zip=Join-Path $env:TEMP 'apache-maven-%MAVEN_VERSION%-bin.zip'; Invoke-WebRequest -Uri 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MAVEN_VERSION%/apache-maven-%MAVEN_VERSION%-bin.zip' -OutFile $zip; Expand-Archive -Path $zip -DestinationPath (Join-Path $env:USERPROFILE '.m2\wrapper') -Force; Remove-Item $zip"
  if errorlevel 1 (
    echo Failed to download Maven.
    exit /b 1
  )
)

call "%MAVEN_DIR%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%
