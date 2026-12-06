@echo off
cd /d "%~dp0"
set JDK=C:\Program Files\Java\jdk-24\bin
dir /b /s src\*.java > build-sources.txt
"%JDK%\javac.exe" -d build @build-sources.txt || exit /b 1
del build-sources.txt
"%JDK%\java.exe" -cp "build;images" Main %*
