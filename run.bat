@echo off
setlocal enabledelayedexpansion

cd /d "%~dp0"

REM --- Auto-detect modern JDK (avoids old JRE 8 on PATH) ---
set "JAVAC_BIN="
set "JAVA_BIN="

if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\javac.exe" (
        set "JAVAC_BIN=%JAVA_HOME%\bin\javac.exe"
        set "JAVA_BIN=%JAVA_HOME%\bin\java.exe"
    )
)

if not defined JAVAC_BIN (
    for /d %%D in ("C:\Program Files\Java\jdk-*") do (
        if exist "%%~fD\bin\javac.exe" (
            set "JAVAC_BIN=%%~fD\bin\javac.exe"
            set "JAVA_BIN=%%~fD\bin\java.exe"
        )
    )
)

if not defined JAVAC_BIN (
    set "JAVAC_BIN=javac"
    set "JAVA_BIN=java"
)

if not exist "out" mkdir "out"

REM --- Collect all main Java source files ---
set "SRC_LIST=out\sources.txt"
if exist "%SRC_LIST%" del /q "%SRC_LIST%"
for /r "src\main\java" %%F in (*.java) do (
    set "P=%%~fF"
    set "P=!P:\=/!"
    echo "!P!">> "%SRC_LIST%"
)

echo [1/2] Compiling Campus Reservation System...
"%JAVAC_BIN%" --release 11 -d out @"%SRC_LIST%"
if errorlevel 1 (
    echo Compilation FAILED!
    exit /b 1
)

REM --- Choose entry point (default: Swing GUI) ---
set "MAIN_CLASS=main.java.com.campus.gui.CampusApp"
if /i "%~1"=="m1"   set "MAIN_CLASS=main.java.com.campus.accounts.Main"
if /i "%~1"=="m2"   set "MAIN_CLASS=main.java.com.campus.catalog.demo.CatalogDemo"
if /i "%~1"=="m3"   set "MAIN_CLASS=main.java.com.campus.reservations.demo.ReservationDemo"
if /i "%~1"=="m4"   set "MAIN_CLASS=main.java.com.campus.approvals.demo.ApprovalDemo"
if /i "%~1"=="m6"   set "MAIN_CLASS=main.java.com.campus.calendar.demo.CalendarReportsDemo"
if /i "%~1"=="demo" set "MAIN_CLASS=main.java.com.campus.calendar.demo.CalendarReportsDemo"

echo [2/2] Launching %MAIN_CLASS% ...
"%JAVA_BIN%" -cp out %MAIN_CLASS%
endlocal
