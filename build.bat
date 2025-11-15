@echo off
echo Cleaning previous compilation...
del *.class

echo Step 1: Compiling base classes...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar" Message.java Config.java

echo Step 2: Compiling PBFT messages...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar" Request.java Reply.java

echo Step 3: Compiling PBFT components...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar" ClientManager.java Replica.java

echo Step 4: Compiling database...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar" Database.java

echo Step 5: Compiling web server...
javac -cp ".;sqlite-jdbc-3.50.3.0.jar" WebServer.java

echo.
echo ✅ Compilation complete!
echo.
echo To run: java -cp ".;sqlite-jdbc-3.50.3.0.jar" WebServer
pause