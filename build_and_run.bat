@echo off
echo ==========================================
echo Building PBFT Bank System with Web Frontend
echo ==========================================

echo Step 1: Cleaning previous compilation...
del *.class 2>nul

echo Step 2: Compiling Java files...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar" Message.java Config.java Request.java Reply.java ClientManager.java Replica.java Database.java WebServer.java

if %ERRORLEVEL% NEQ 0 (
    echo.
    echo ❌ COMPILATION FAILED! Please check errors above.
    pause
    exit /b 1
)

echo.
echo ✅ Compilation successful!
echo.
echo Step 3: Starting PBFT Web Server...
echo.
echo 🌐 Web Interface: http://localhost:8080
echo 👤 Demo Accounts:
echo    Username: alice, Password: password (Client A)
echo    Username: bob, Password: password (Client B)  
echo    Username: charlie, Password: password (Client C)
echo.
echo Press Ctrl+C to stop the server
echo ==========================================
echo.

java -cp ".;sqlite-jdbc-3.50.3.0.jar" WebServer