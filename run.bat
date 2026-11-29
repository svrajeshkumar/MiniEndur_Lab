@echo off
REM Run MiniEndur. No arguments = interactive menu.
REM Examples:  run.bat blotter   ^|  run.bat run Day01_HelloJvs   ^|  run.bat history 1003
if not exist out call build.bat
java -cp out minendur.MiniEndur %*
