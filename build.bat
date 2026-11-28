@echo off
setlocal

rem Build portabel: semua toolchain ada di E:\DevTools dan E:\AndroidSdk.
rem Tidak butuh admin, tidak butuh Android Studio terinstall.
rem Contoh: build.bat assembleDebug   /   build.bat installDebug

set "JAVA_HOME=E:\DevTools\jdk17\jdk-17.0.21.1+2"
set "ANDROID_HOME=E:\AndroidSdk"
set "ANDROID_SDK_ROOT=E:\AndroidSdk"
set "ANDROID_NDK_HOME=E:\AndroidSdk\ndk\26.3.11579264"
set "NDK_HOME=E:\AndroidSdk\ndk\26.3.11579264"
set "RUSTUP_HOME=E:\DevTools\rustup"
set "CARGO_HOME=E:\DevTools\cargo"
set "GRADLE_USER_HOME=E:\DevTools\gradle-home"
set "RUST_ANDROID_GRADLE_PYTHON_COMMAND=python"
set "TMP=E:\DevTools\tmp"
set "TEMP=E:\DevTools\tmp"
set "PATH=%JAVA_HOME%\bin;%CARGO_HOME%\bin;E:\DevTools\mingw\mingw64\bin;E:\AndroidSdk\platform-tools;%PATH%"

cd /d "%~dp0"
call gradlew.bat %*
exit /b %ERRORLEVEL%
