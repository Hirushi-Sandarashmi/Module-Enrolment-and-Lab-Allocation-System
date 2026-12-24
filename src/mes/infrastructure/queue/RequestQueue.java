package mes.infrastructure.queue;

/** A bounded FIFO request buffer shared by producer and consumer threads. */
public interface RequestQueue<T> {
    void submit(T request) throws InterruptedException;
    T take() throws InterruptedException;
    void close();
}
