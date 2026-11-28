@echo off
setlocal

rem ---------------------------------------------------------------------
rem  Builds BulkMine for every Minecraft version and loader and puts the
rem  jars in dist\<version>\.
rem
rem    build.bat              run the game tests of every build, then build
rem    build.bat --no-tests   build only
rem
rem  The client smoke tests open Minecraft windows, so they are not part of
rem  this; run them with: bash tools/testall.sh --client
rem
rem  The version comes from [mod] version in stonecutter.properties.toml, so
rem  there is only ever one place to change it. Needs Git for Windows' bash,
rem  which runs the scripts in tools\.
rem ---------------------------------------------------------------------

cd /d "%~dp0"

set "RUN_TESTS=1"
if /i "%~1"=="--no-tests" set "RUN_TESTS=0"
if /i "%~1"=="-n" set "RUN_TESTS=0"

set "BASH=bash"
if exist "%ProgramFiles%\Git\bin\bash.exe" set "BASH=%ProgramFiles%\Git\bin\bash.exe"

if "%RUN_TESTS%"=="1" (
	echo [build] running the game tests of every build...
	"%BASH%" tools/testall.sh
	rem Tests gate the build on purpose: a jar that fails them should never
	rem reach dist\, because that is the folder people hand around.
	if errorlevel 1 (
		echo.
		echo [build] game tests FAILED -- dist\ was left untouched.
		echo [build] see build\testall\summary.txt
		exit /b 1
	)
)

"%BASH%" tools/buildall.sh
if errorlevel 1 (
	echo.
	echo [build] build FAILED -- see build\testall\buildall.log
	exit /b 1
)
exit /b 0
