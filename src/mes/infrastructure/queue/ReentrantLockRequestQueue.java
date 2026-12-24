package mes.infrastructure.queue;

import java.util.ArrayDeque;
import java.util.Objects;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * PC2: bounded FIFO queue implemented with ReentrantLock and Conditions.
 * Producers wait on notFull; consumers wait on notEmpty.
 */
public final class ReentrantLockRequestQueue<T> implements RequestQueue<T> {
    private final ArrayDeque<T> items = new ArrayDeque<>();
    private final int capacity;
    private final ReentrantLock lock;
    private final Condition notFull;
    private final Condition notEmpty;
    private boolean closed;

    public ReentrantLockRequestQueue(int capacity) {
        this(capacity, true);
    }

    public ReentrantLockRequestQueue(int capacity, boolean fair) {
        if (capacity <= 0) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
        this.lock = new ReentrantLock(fair);
        this.notFull = lock.newCondition();
        this.notEmpty = lock.newCondition();
    }

    @Override
    public void submit(T request) throws InterruptedException {
        Objects.requireNonNull(request, "request");
        lock.lockInterruptibly();
        try {
            while (items.size() == capacity && !closed) notFull.await();
            if (closed) throw new IllegalStateException("queue is closed; request not accepted");
            items.addLast(request);
            notEmpty.signal();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public T take() throws InterruptedException {
        lock.lockInterruptibly();
        try {
            while (items.isEmpty() && !closed) notEmpty.await();
            if (items.isEmpty()) return null; // Closed and drained: end worker cleanly.
            T next = items.removeFirst();
            notFull.signal();
            return next;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void close() {
        lock.lock();
        try {
            closed = true;
            notFull.signalAll();
            notEmpty.signalAll();
        } finally {
            lock.unlock();
        }
    }

    public int size() {
        lock.lock();
        try { return items.size(); }
        finally { lock.unlock(); }
    }

    public int capacity() { return capacity; }
}
