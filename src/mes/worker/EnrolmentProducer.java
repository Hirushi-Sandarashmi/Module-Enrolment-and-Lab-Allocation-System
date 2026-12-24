package mes.worker;

import mes.infrastructure.queue.RequestQueue;
import mes.model.EnrolmentRequest;
import java.util.List;
import java.util.Objects;

/** One producer owns one workload and submits its commands to a shared queue. */
public final class EnrolmentProducer implements Runnable {
    private final RequestQueue<EnrolmentRequest> queue;
    private final List<EnrolmentRequest> workload;

    public EnrolmentProducer(RequestQueue<EnrolmentRequest> queue, List<EnrolmentRequest> workload) {
        this.queue = Objects.requireNonNull(queue);
        this.workload = List.copyOf(workload);
    }

    @Override public void run() {
        try {
            for (EnrolmentRequest request : workload) queue.submit(request);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
