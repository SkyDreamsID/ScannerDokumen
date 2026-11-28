@echo off
setlocal

rem Install APK release ke HP Android yang tersambung lewat USB.
rem Syarat: USB debugging aktif di HP.

set "APK=%~dp0app\build\outputs\apk\release\app-release.apk"
set "PATH=E:\AndroidSdk\platform-tools;%PATH%"

if not exist "%APK%" (
    echo APK release belum ada. Jalankan dulu: build.bat assembleRelease
    exit /b 1
)

echo Mencari perangkat...
adb devices
adb get-state >NUL 2>NUL
if errorlevel 1 (
    echo Tidak ada perangkat. Colok HP lewat USB dan aktifkan USB debugging.
    exit /b 1
)

echo Menginstall %APK% ...
adb install -r "%APK%"
if errorlevel 1 (
    echo Install gagal. Coba cek notifikasi di HP / izinkan install via USB.
    exit /b 1
)

echo Selesai. Buka "Scan Dokumen" di HP.
