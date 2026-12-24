package mes.worker;

import mes.model.SystemSnapshot;
import mes.application.EnrolmentRecords;
import java.util.Objects;
import java.util.function.Consumer;

/** Reader task obtains a single consistent immutable snapshot per iteration. */
public final class EnrolmentReader implements Runnable {
    private final EnrolmentRecords store;
    private final int readCount;
    private final Consumer<SystemSnapshot> snapshotSink;

    public EnrolmentReader(EnrolmentRecords store, int readCount, Consumer<SystemSnapshot> snapshotSink) {
        this.store = Objects.requireNonNull(store);
        if (readCount < 0) throw new IllegalArgumentException("readCount must not be negative");
        this.readCount = readCount;
        this.snapshotSink = Objects.requireNonNull(snapshotSink);
    }

    @Override public void run() {
        for (int i = 0; i < readCount && !Thread.currentThread().isInterrupted(); i++)
            snapshotSink.accept(store.snapshot());
    }
}
