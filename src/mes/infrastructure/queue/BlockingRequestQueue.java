package mes.infrastructure.queue;

import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;

/** PC3 bounded FIFO buffer backed by the JDK BlockingQueue implementation. */
public final class BlockingRequestQueue<T> implements RequestQueue<T> {
    private final ArrayBlockingQueue<T> items;
    private volatile boolean closed;
    public BlockingRequestQueue(int capacity, boolean fair) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        items = new ArrayBlockingQueue<>(capacity, fair);
    }
    @Override public void submit(T item) throws InterruptedException {
        Objects.requireNonNull(item);
        while (!closed) {
            if (items.offer(item, 100, java.util.concurrent.TimeUnit.MILLISECONDS)) return;
        }
        throw new IllegalStateException("queue closed");
    }
    @Override public T take() throws InterruptedException {
        while (true) {
            T item = items.poll(100, java.util.concurrent.TimeUnit.MILLISECONDS);
            if (item != null) return item;
            if (closed && items.isEmpty()) return null;
        }
    }
    @Override public void close() { closed = true; }
}
