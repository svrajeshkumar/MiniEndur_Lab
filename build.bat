@echo off
REM Compile MiniEndur (needs JDK 17+ on PATH)
if exist out rmdir /s /q out
dir /s /b src\*.java > sources.txt
javac --release 17 -d out @sources.txt
if errorlevel 1 (echo BUILD FAILED & exit /b 1)
del sources.txt
echo BUILD OK
