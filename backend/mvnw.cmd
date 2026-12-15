@echo off
setlocal enabledelayedexpansion

set "MAVEN_VERSION=3.9.9"
set "WRAPPER_DIR=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MAVEN_VERSION%"
set "MVN_BIN=%WRAPPER_DIR%\apache-maven-%MAVEN_VERSION%\bin\mvn.cmd"

if not exist "%MVN_BIN%" (
    echo [mvnw] Downloading Apache Maven %MAVEN_VERSION% ...
    if not exist "%WRAPPER_DIR%" mkdir "%WRAPPER_DIR%"
    powershell -NoProfile -ExecutionPolicy Bypass -Command "$urls = @('https://mirrors.aliyun.com/apache/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.zip', 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.9/apache-maven-3.9.9-bin.zip'); $zip = '%WRAPPER_DIR%\maven.zip'; $ok = $false; foreach ($u in $urls) { try { Invoke-WebRequest -Uri $u -OutFile $zip -UseBasicParsing; $ok = $true; break } catch {} }; if (-not $ok) { exit 1 }; Expand-Archive -Path $zip -DestinationPath '%WRAPPER_DIR%' -Force; Remove-Item $zip -Force"
    if errorlevel 1 (
        echo [mvnw] Failed to download Apache Maven %MAVEN_VERSION%.
        exit /b 1
    )
)

call "%MVN_BIN%" %*
exit /b %ERRORLEVEL%
