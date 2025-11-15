@echo off
echo 🔧 Compiling PBFT Bank System...

echo Cleaning previous builds...
del *.class 2>nul

echo Compiling Java files...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar" *.java

if %errorlevel% neq 0 (
    echo.
    echo ❌ Compilation failed! Trying individual files...
    echo.
    javac -cp ".;sqlite-jdbc-3.50.3.0.jar" Config.java
    javac -cp ".;sqlite-jdbc-3.50.3.0.jar" Request.java
    javac -cp ".;sqlite-jdbc-3.50.3.0.jar" Reply.java
    javac -cp ".;sqlite-jdbc-3.50.3.0.jar" Message.java
    javac -cp ".;sqlite-jdbc-3.50.3.0.jar" Database.java
    javac -cp ".;sqlite-jdbc-3.50.3.0.jar" Replica.java
    javac -cp ".;sqlite-jdbc-3.50.3.0.jar" ClientManager.java
    javac -cp ".;sqlite-jdbc-3.50.3.0.jar" WebServer.java
)

echo.
echo 📋 Compiled class files:
dir *.class

if exist WebServer.class (
    echo.
    echo 🚀 Starting WebServer...
    java -cp ".;sqlite-jdbc-3.50.3.0.jar" WebServer
) else (
    echo.
    echo ❌ WebServer.class not found - compilation failed!
)

pause