@echo off
echo ==========================================
echo Compiling PBFT Bank System
echo ==========================================

echo Step 1: Compiling base classes...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar;gson-2.13.1.jar" Message.java

echo Step 2: Compiling PBFT messages...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar;gson-2.13.1.jar" Request.java
javac -cp ".;sqlite-jdbc-3.50.3.0.jar;gson-2.13.1.jar" Reply.java
javac -cp ".;sqlite-jdbc-3.50.3.0.jar;gson-2.13.1.jar" Config.java

echo Step 3: Compiling PBFT components...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar;gson-2.13.1.jar" ClientManager.java
javac -cp ".;sqlite-jdbc-3.50.3.0.jar;gson-2.13.1.jar" Replica.java

echo Step 4: Compiling database...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar;gson-2.13.1.jar" Database.java

echo Step 5: Compiling web server...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar;gson-2.13.1.jar" WebServer.java

echo.
echo ✅ All files compiled successfully!
echo.
echo To run the system:
echo java -cp ".;sqlite-jdbc-3.50.3.0.jar;gson-2.13.1.jar" WebServer
echo.
pause