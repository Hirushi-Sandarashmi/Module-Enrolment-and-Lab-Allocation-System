package mes.readerswriters;

import java.util.concurrent.locks.ReentrantLock;

/** RW3 exclusive writer coordination; readers consume one published immutable snapshot. */
public final class SnapshotStateAccess implements StateAccess {
    private final ReentrantLock writer = new ReentrantLock(true);
    @Override public void lockRead() { /* Immutable published snapshots need no reader lock. */ }
    @Override public void unlockRead() { }
    @Override public void lockWrite() { writer.lock(); }
    @Override public void unlockWrite() { writer.unlock(); }
    @Override public String strategyName() { return "RW3 CopyOnWrite immutable snapshots"; }
}
