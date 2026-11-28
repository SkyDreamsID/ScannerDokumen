@echo off
setlocal

rem Jalankan AVD ScannerTest (API 35, x86_64) dengan rendering software.
rem WHPX aktif, jadi jangan pakai -accel on.

rem PENTING: pakai path LENGKAP ke emulator.exe.
rem Kalau cuma ditulis "emulator", cmd.exe menemukan emulator.bat di folder
rem ini (current directory didahulukan sebelum PATH) lalu memanggil file ini
rem lagi terus-menerus -> recursion dan banyak jendela terminal.

set "EMULATOR_EXE=E:\AndroidSdk\emulator\emulator.exe"
set "ANDROID_HOME=E:\AndroidSdk"
set "ANDROID_SDK_ROOT=E:\AndroidSdk"
set "ANDROID_AVD_HOME=E:\DevTools\avd"
set "TMP=E:\DevTools\tmp"
set "TEMP=E:\DevTools\tmp"

if not exist "%EMULATOR_EXE%" (
    echo emulator.exe tidak ditemukan di %EMULATOR_EXE%
    exit /b 1
)

rem Kalau emulator sudah jalan, jangan buka instance kedua.
tasklist /FI "IMAGENAME eq emulator.exe" /FO CSV /NH 2>NUL | find /I "emulator.exe" >NUL
if not errorlevel 1 (
    echo Emulator sudah berjalan. Tidak membuka instance baru.
    exit /b 0
)

echo Menyalakan AVD ScannerTest...
start "Android Emulator - ScannerTest" "%EMULATOR_EXE%" -avd ScannerTest -gpu swiftshader -no-boot-anim -no-snapshot -memory 2048 -cores 4 %*
echo Selesai. Cek dengan: adb devices
