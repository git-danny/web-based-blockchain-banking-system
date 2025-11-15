@echo off
setlocal enabledelayedexpansion

echo ==========================================
echo PBFT Test Runner
echo ==========================================

if "%1"=="" (
    goto :usage
)

if "%1"=="debug" (
    echo RUNNING SIGNATURE DEBUG TEST
    java DebugTest
    goto :end
)

if "%1"=="quick" (
    echo RUNNING QUICK FUNCTIONALITY TEST
    goto :quick_test
)

if "%1"=="full" (
    echo RUNNING FULL TEST SUITE
    java Main
    goto :end
)

if "%1"=="byzantine" (
    echo RUNNING BYZANTINE FAULT TOLERANCE TEST
    goto :byzantine_test
)

if "%1"=="stress" (
    echo RUNNING STRESS TEST
    goto :stress_test
)

:usage
echo.
echo Usage: test.bat ^[debug^|quick^|full^|byzantine^|stress^]
echo.
echo Test options:
echo   debug     - Test signature verification and key setup
echo   quick     - Run basic functionality test
echo   full      - Run comprehensive test suite
echo   byzantine - Test Byzantine fault tolerance
echo   stress    - Test with multiple concurrent requests
goto :end

:quick_test
echo public class QuickTest { > QuickTest.java
echo public static void main(String[] args) throws Exception { >> QuickTest.java
echo     System.out.println("=== PBFT QUICK TEST ==="); >> QuickTest.java
echo     Config.initKeys(); >> QuickTest.java
echo     for (int i = 0; i ^< Config.N; i++^) Config.live.add(i); >> QuickTest.java
echo     java.util.List^<Replica^> replicas = new java.util.ArrayList^<^>(); >> QuickTest.java
echo     for (int i = 0; i ^< Config.N; i++^) { >> QuickTest.java
echo         Replica replica = new Replica(i); >> QuickTest.java
echo         replica.start(); >> QuickTest.java
echo         replicas.add(replica); >> QuickTest.java
echo     } >> QuickTest.java
echo     ClientManager cm = new ClientManager(); >> QuickTest.java
echo     Thread.sleep(3000); >> QuickTest.java
echo     cm.sendRequest(Request.createBalanceQuery("A", 0), 0); >> QuickTest.java
echo     cm.sendRequest(Request.createBalanceQuery("B", 1), 1); >> QuickTest.java
echo     Thread.sleep(4000); >> QuickTest.java
echo     cm.sendRequest(Request.createTransfer("A", "B", 3, 0), 0); >> QuickTest.java
echo     Thread.sleep(6000); >> QuickTest.java
echo     cm.sendRequest(Request.createBalanceQuery("A", 0), 0); >> QuickTest.java
echo     cm.sendRequest(Request.createBalanceQuery("B", 1), 1); >> QuickTest.java
echo     Thread.sleep(4000); >> QuickTest.java
echo     cm.stop(); >> QuickTest.java
echo     for (Replica replica : replicas^) replica.stopReplica(); >> QuickTest.java
echo     System.out.println("=== QUICK TEST COMPLETE ==="); >> QuickTest.java
echo } >> QuickTest.java
javac QuickTest.java
java QuickTest
del QuickTest.java QuickTest.class
goto :end

:byzantine_test
echo public class ByzantineTest { > ByzantineTest.java
echo public static void main(String[] args) throws Exception { >> ByzantineTest.java
echo     System.out.println("=== BYZANTINE FAULT TOLERANCE TEST ==="); >> ByzantineTest.java
echo     Config.initKeys(); >> ByzantineTest.java
echo     for (int i = 0; i ^< Config.N; i++^) Config.live.add(i); >> ByzantineTest.java
echo     Config.byzantine.add(1); >> ByzantineTest.java
echo     Config.attacks = "equivocation"; >> ByzantineTest.java
echo     System.out.println("Node 1 configured as Byzantine"); >> ByzantineTest.java
echo     java.util.List^<Replica^> replicas = new java.util.ArrayList^<^>(); >> ByzantineTest.java
echo     for (int i = 0; i ^< Config.N; i++^) { >> ByzantineTest.java
echo         Replica replica = new Replica(i); >> ByzantineTest.java
echo         replica.start(); >> ByzantineTest.java
echo         replicas.add(replica); >> ByzantineTest.java
echo     } >> ByzantineTest.java
echo     ClientManager cm = new ClientManager(); >> ByzantineTest.java
echo     Thread.sleep(3000); >> ByzantineTest.java
echo     cm.sendRequest(Request.createBalanceQuery("A", 0), 0); >> ByzantineTest.java
echo     cm.sendRequest(Request.createTransfer("A", "B", 2, 0), 0); >> ByzantineTest.java
echo     Thread.sleep(8000); >> ByzantineTest.java
echo     cm.sendRequest(Request.createBalanceQuery("A", 0), 0); >> ByzantineTest.java
echo     cm.sendRequest(Request.createBalanceQuery("B", 1), 1); >> ByzantineTest.java
echo     Thread.sleep(4000); >> ByzantineTest.java
echo     cm.stop(); >> ByzantineTest.java
echo     for (Replica replica : replicas^) replica.stopReplica(); >> ByzantineTest.java
echo     Config.byzantine.clear(); >> ByzantineTest.java
echo     Config.attacks = ""; >> ByzantineTest.java
echo     System.out.println("=== BYZANTINE TEST COMPLETE ==="); >> ByzantineTest.java
echo } >> ByzantineTest.java
javac ByzantineTest.java
java ByzantineTest
del ByzantineTest.java ByzantineTest.class
goto :end

:stress_test
echo public class StressTest { > StressTest.java
echo public static void main(String[] args) throws Exception { >> StressTest.java
echo     System.out.println("=== STRESS TEST ==="); >> StressTest.java
echo     Config.initKeys(); >> StressTest.java
echo     for (int i = 0; i ^< Config.N; i++^) Config.live.add(i); >> StressTest.java
echo     java.util.List^<Replica^> replicas = new java.util.ArrayList^<^>(); >> StressTest.java
echo     for (int i = 0; i ^< Config.N; i++^) { >> StressTest.java
echo         Replica replica = new Replica(i); >> StressTest.java
echo         replica.start(); >> StressTest.java
echo         replicas.add(replica); >> StressTest.java
echo     } >> StressTest.java
echo     ClientManager cm = new ClientManager(); >> StressTest.java
echo     Thread.sleep(3000); >> StressTest.java
echo     System.out.println("Sending multiple concurrent requests..."); >> StressTest.java
echo     for (int i = 0; i ^< 5; i++^) { >> StressTest.java
echo         for (int clientId = 0; clientId ^< 3; clientId++^) { >> StressTest.java
echo             String from = Request.getClientIdFromNumber(clientId); >> StressTest.java
echo             String to = Request.getClientIdFromNumber((clientId + 1^) %% 3^); >> StressTest.java
echo             Request req = Request.createTransfer(from, to, 1, clientId); >> StressTest.java
echo             cm.sendRequest(req, clientId); >> StressTest.java
echo             System.out.println("Sent transfer: " + from + " -^> " + to + " (1 unit)"); >> StressTest.java
echo         } >> StressTest.java
echo         Thread.sleep(1000); >> StressTest.java
echo     } >> StressTest.java
echo     Thread.sleep(10000); >> StressTest.java
echo     System.out.println("Final balance checks..."); >> StressTest.java
echo     for (int clientId = 0; clientId ^< 3; clientId++^) { >> StressTest.java
echo         String clientChar = Request.getClientIdFromNumber(clientId); >> StressTest.java
echo         cm.sendRequest(Request.createBalanceQuery(clientChar, clientId), clientId); >> StressTest.java
echo     } >> StressTest.java
echo     Thread.sleep(5000); >> StressTest.java
echo     cm.stop(); >> StressTest.java
echo     for (Replica replica : replicas^) replica.stopReplica(); >> StressTest.java
echo     System.out.println("=== STRESS TEST COMPLETE ==="); >> StressTest.java
echo } >> StressTest.java
javac StressTest.java
java StressTest
del StressTest.java StressTest.class
goto :end

:end
echo.
echo Test completed.
pause