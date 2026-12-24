package mes.infrastructure.queue;

import java.util.ArrayDeque;
import java.util.Objects;

/** PC1 bounded FIFO buffer using this object's intrinsic monitor. */
public final class MonitorRequestQueue<T> implements RequestQueue<T> {
    private final ArrayDeque<T> items = new ArrayDeque<>();
    private final int capacity;
    private boolean closed;
    public MonitorRequestQueue(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
    }
    @Override public synchronized void submit(T item) throws InterruptedException {
        Objects.requireNonNull(item);
        while (items.size() == capacity && !closed) wait();
        if (closed) throw new IllegalStateException("queue closed");
        items.addLast(item);
        notifyAll();
    }
    @Override public synchronized T take() throws InterruptedException {
        while (items.isEmpty() && !closed) wait();
        if (items.isEmpty()) return null;
        T item = items.removeFirst();
        notifyAll();
        return item;
    }
    @Override public synchronized void close() { closed = true; notifyAll(); }
}
