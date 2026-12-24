## PC2 choice

This project uses `ReentrantLock` with two `Condition`s (`notFull` and `notEmpty`) for PC2, following the lecturer preference recorded in the assignment discussion. The supplied written brief is inconsistent: section 4.1 says ReentrantLock while section 6.1 labels PC2 “Semaphores”. Keep this note in the final report and cite the discussion/lecture basis for the chosen interpretation.

The implementation is `src/mes/concurrency/pc/ReentrantLockRequestQueue.java`. Producers wait in a `while` loop on `notFull`; consumers wait on `notEmpty`. Each condition is associated with the same lock. `close()` wakes all waiters, lets consumers drain queued requests, and makes an empty closed queue return `null` so workers can terminate.
