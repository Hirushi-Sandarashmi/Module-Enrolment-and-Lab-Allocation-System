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
## Run benchmark comparison

After compiling, run:

```powershell
java -cp .\out mes.benchmark.BenchmarkRunner .\benchmark-results.csv
```

This performs one unreported 2,000-operation JVM warm-up for each strategy/workload/contention setup, then writes 162 measured rows (nine configurations, three workloads, two contention levels, three repetitions). It overwrites the named CSV file.

- Workload `0`: 90% reads / 10% writes; `1`: 50% / 50%; `2`: 10% reads / 90% writes.
- Contention `0`: low (2 producers, 2 consumers, 4 readers); `1`: high (10 producers, 10 consumers, 20 readers).
- Compare rows with the same workload and contention. Higher throughput is better; lower median and P95 latencies are better. Check that expected and completed operation counts match and failures are zero.
- Read and write latency are reported separately in nanoseconds, so sub-microsecond reads are not rounded down to zero. Producer submit and consumer wait columns show average queue wait times.
