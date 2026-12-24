package mes.readerswriters;

import java.util.concurrent.Semaphore;

/** RW1 first-reader/last-reader semaphore solution with a fair turnstile. */
public final class SemaphoreStateAccess implements StateAccess {
    private final Semaphore turnstile = new Semaphore(1, true);
    private final Semaphore roomEmpty = new Semaphore(1, true);
    private final Semaphore readerMutex = new Semaphore(1, true);
    private int readers;
    @Override public void lockRead() {
        turnstile.acquireUninterruptibly(); turnstile.release();
        readerMutex.acquireUninterruptibly();
        try { if (++readers == 1) roomEmpty.acquireUninterruptibly(); }
        finally { readerMutex.release(); }
    }
    @Override public void unlockRead() {
        readerMutex.acquireUninterruptibly();
        try { if (--readers == 0) roomEmpty.release(); }
        finally { readerMutex.release(); }
    }
    @Override public void lockWrite() { turnstile.acquireUninterruptibly(); roomEmpty.acquireUninterruptibly(); }
    @Override public void unlockWrite() { roomEmpty.release(); turnstile.release(); }
    @Override public String strategyName() { return "RW1 Semaphore"; }
}
