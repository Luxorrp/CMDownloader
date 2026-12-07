@echo off
cd /d "%~dp0"
where gradle >nul 2>nul
if errorlevel 1 (
  echo Instale Gradle 8.9, Java 17 e Android SDK 35 e configure o PATH.
  pause
  exit /b 1
)
call gradle --no-daemon :app:assembleDebug
if errorlevel 1 (
  echo A compilacao falhou. Consulte o log acima.
  pause
  exit /b 1
)
copy /y "app\build\outputs\apk\debug\app-debug.apk" "CM Downloader.apk"
echo APK gerado: CM Downloader.apk
pause
