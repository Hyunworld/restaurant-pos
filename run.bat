@echo off
rem Compile and run (double-click this file)
cd /d "%~dp0"
if not exist out mkdir out
javac -encoding UTF-8 -d out src\restaurant\*.java src\restaurant\code\*.java src\restaurant\file\*.java src\restaurant\listener\*.java src\restaurant\manager\*.java src\restaurant\model\*.java src\restaurant\ui\*.java
if errorlevel 1 (
  echo Compile failed. Check that JDK 17 or later is installed.
  pause
  exit /b 1
)
java -cp out restaurant.RestaurantApp
