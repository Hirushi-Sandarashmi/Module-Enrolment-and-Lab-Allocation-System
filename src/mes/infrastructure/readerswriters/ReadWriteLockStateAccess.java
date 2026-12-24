package mes.readerswriters;

import java.util.concurrent.locks.ReentrantReadWriteLock;

/** RW2 shared-read / exclusive-write access. */
public final class ReadWriteLockStateAccess implements StateAccess {
    private final ReentrantReadWriteLock lock;
    public ReadWriteLockStateAccess(boolean fair) { lock = new ReentrantReadWriteLock(fair); }
    @Override public void lockRead() { lock.readLock().lock(); }
    @Override public void unlockRead() { lock.readLock().unlock(); }
    @Override public void lockWrite() { lock.writeLock().lock(); }
    @Override public void unlockWrite() { lock.writeLock().unlock(); }
    @Override public String strategyName() { return "RW2 ReentrantReadWriteLock"; }
}
