@echo off
echo 🔧 Fixing and starting PBFT Bank System...

taskkill /f /im java.exe 2>nul
timeout /t 2 >nul

echo Recompiling with fixes...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar" *.java

echo.
echo 🚀 Starting fixed server...
echo 📍 Open: http://localhost:8081
echo 👤 Use: alice/password
echo.
java -cp ".;sqlite-jdbc-3.50.3.0.jar" WebServer