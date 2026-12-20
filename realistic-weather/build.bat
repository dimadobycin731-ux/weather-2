@echo off
rem Builds the mod jar. Requires JDK 17 (NOT 21) on PATH. Downloads Gradle 8.1.1 on first run.
setlocal
java -version 2>&1 | findstr /C:"17." >nul
if errorlevel 1 (
  echo [!] Java 17 not found as default "java". Install JDK 17 ^(e.g. Temurin 17^) and set JAVA_HOME / PATH to it.
  pause
  exit /b 1
)
if not exist ".gradle-dist\gradle-8.1.1\bin\gradle.bat" (
  mkdir .gradle-dist 2>nul
  powershell -NoProfile -Command "Invoke-WebRequest https://services.gradle.org/distributions/gradle-8.1.1-bin.zip -OutFile .gradle-dist\gradle.zip; Expand-Archive .gradle-dist\gradle.zip -DestinationPath .gradle-dist -Force"
)
call .gradle-dist\gradle-8.1.1\bin\gradle.bat build --no-daemon
echo.
echo Done. The mod jar is in build\libs\  (use the one WITHOUT "-sources" in its name)
pause
