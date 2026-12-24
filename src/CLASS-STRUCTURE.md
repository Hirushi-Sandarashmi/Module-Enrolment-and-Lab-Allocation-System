# Class layout

The project separates the graphical application, concurrency mechanisms, domain state, worker threads and test code:

- `mes.model`: requests, results, statuses and immutable snapshots.
- `mes.infrastructure.queue`: monitor, ReentrantLock/Condition and BlockingQueue implementations.
- `mes.readerswriters`: Semaphore, ReentrantReadWriteLock and snapshot-based access strategies.
- `mes.service`: module, lab, enrolment, waitlist and capacity business rules.
- `mes.worker`: student request consumer, reader and lecturer capacity-request producer.
- `mes.auth`: demo accounts and role-based login.
- `mes.configuration`: factory for all nine strategy combinations.
- `mes.testing`: correctness scenarios shared by the nine configurations.
- `mes.benchmark`: benchmark runner.
- `Main.java`: Swing desktop interface.

Each public Java class is stored in its own source file. PC2 uses ReentrantLock and Conditions, following the lecturer discussion; the brief and rubric label PC2 inconsistently.
