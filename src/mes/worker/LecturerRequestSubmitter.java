package mes.worker;

import mes.infrastructure.queue.RequestQueue;
import mes.model.EnrolmentRequest;
import java.util.Objects;
import java.util.function.Consumer;

/** Lecturer-side producer that submits capacity changes to the shared bounded request queue. */
public final class LecturerRequestSubmitter implements Runnable {
    private final RequestQueue<EnrolmentRequest> queue;
    private final EnrolmentRequest request;
    private final Consumer<String> failureSink;

    public LecturerRequestSubmitter(RequestQueue<EnrolmentRequest> queue, EnrolmentRequest request, Consumer<String> failureSink) {
        this.queue=Objects.requireNonNull(queue);
        this.request=Objects.requireNonNull(request);
        this.failureSink=Objects.requireNonNull(failureSink);
    }

    @Override public void run() {
        try { queue.submit(request); }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            failureSink.accept("Capacity request "+request.requestId()+" was interrupted before it reached the request queue.");
        }
    }
}
