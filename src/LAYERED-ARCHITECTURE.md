# Layered architecture

- `mes.model`: immutable request and result types, identifiers and snapshots.
- `mes.service`: shared enrolment state and business rules.
- `mes.application`: application-facing read/write contract.
- `mes.infrastructure.queue`: bounded Producer–Consumer strategies.
- `mes.readerswriters`: shared-state access strategies.
- `mes.worker`: request consumers, reader tasks and lecturer request producers.
- `mes.auth`: login and stored role assignments.
- `Main.java`: Swing presentation layer and actor workflows.

Student and lecturer requests flow through the selected bounded queue to a consumer, which applies the complete state change under the selected Readers–Writers strategy. The user interface reads current snapshots and module/lab availability through the shared records service.
