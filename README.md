# Module Enrolment and Lab Allocation System

A Java Swing application for managing module enrolment and laboratory allocation. It includes role-based student, module leader and registrar screens, FIFO waiting lists, and interchangeable concurrency strategies.

## Features

- Students browse modules, request enrolment with a chosen or automatically assigned lab, withdraw and view their status.
- Module leaders review enrolled students and waiting lists, and request module or lab capacity increases.
- Registrars create modules and lab groups, then open or close enrolment.
- Three Producer–Consumer queues: monitor, ReentrantLock with Conditions, and BlockingQueue.
- Three Readers–Writers strategies: Semaphore, ReentrantReadWriteLock, and immutable snapshots with CopyOnWriteArrayList.
- Startup selection for all nine strategy combinations.

## Run in IntelliJ IDEA

1. Open this folder as a Java project and select a JDK 17 or newer.
2. Run `src/Main.java`.
3. Choose one Producer–Consumer strategy and one Readers–Writers strategy in the startup dialog.

Demo accounts are configured in `src/mes/auth/AuthenticationService.java`.

## Compile and run from PowerShell

From the project folder:

```powershell
$sourceFiles = Get-ChildItem .\src -Recurse -Filter *.java | ForEach-Object FullName
javac -d .\out $sourceFiles
java -cp .\out Main
```

## Run correctness checks

```powershell
java -cp .\out mes.testing.CorrectnessSuite
```

The suite runs ten concurrency scenarios over all nine strategy combinations.

## PC2 choice

PC2 uses `ReentrantLock` and Conditions, following the lecturer discussion. The supplied coursework materials label PC2 inconsistently; see [PC2-DECISION.md](PC2-DECISION.md).
