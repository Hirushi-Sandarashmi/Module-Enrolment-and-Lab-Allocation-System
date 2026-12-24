package mes.configuration;

import mes.infrastructure.queue.BlockingRequestQueue;
import mes.infrastructure.queue.MonitorRequestQueue;
import mes.infrastructure.queue.ReentrantLockRequestQueue;
import mes.infrastructure.queue.RequestQueue;
import mes.model.EnrolmentRequest;
import mes.readerswriters.ReadWriteLockStateAccess;
import mes.readerswriters.SemaphoreStateAccess;
import mes.readerswriters.SnapshotStateAccess;
import mes.readerswriters.StateAccess;

/** Creates any of the nine queue/records strategy pairs from the command line IDs. */
public final class StrategyFactory {
    private StrategyFactory() { }
    public static RequestQueue<EnrolmentRequest> queue(String pc, int capacity) {
        return switch (pc.toUpperCase()) {
            case "PC1" -> new MonitorRequestQueue<>(capacity);
            case "PC2" -> new ReentrantLockRequestQueue<>(capacity, true);
            case "PC3" -> new BlockingRequestQueue<>(capacity, true);
            default -> throw new IllegalArgumentException("PC must be PC1, PC2 or PC3");
        };
    }
    public static StateAccess records(String rw, boolean fair) {
        return switch (rw.toUpperCase()) {
            case "RW1" -> new SemaphoreStateAccess();
            case "RW2" -> new ReadWriteLockStateAccess(fair);
            case "RW3" -> new SnapshotStateAccess();
            default -> throw new IllegalArgumentException("RW must be RW1, RW2 or RW3");
        };
    }
}
