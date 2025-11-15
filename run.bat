@echo off
echo 🔧 PBFT Bank System - Starting...
echo.

echo Killing any existing Java processes...
taskkill /f /im java.exe >nul 2>&1

echo Waiting for system cleanup...
timeout /t 3 /nobreak >nul

echo Compiling Java files...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar" *.java

if %errorlevel% neq 0 (
    echo ❌ Compilation failed!
    echo Please check for errors above.
    pause
    exit /b 1
)

echo ✅ Compilation successful!
echo.
echo 🚀 Starting PBFT Bank Web Server...
echo ==========================================
java -cp ".;sqlite-jdbc-3.50.3.0.jar" WebServer

pause