package mes.worker;

import mes.infrastructure.queue.RequestQueue;
import mes.model.EnrolmentRequest;
import mes.model.RequestType;
import mes.application.EnrolmentRecords;
import java.util.Objects;
import java.util.function.Consumer;

/** Consumer retrieves commands; the store performs the protected business transaction. */
public final class EnrolmentConsumer implements Runnable {
    private final RequestQueue<EnrolmentRequest> queue;
    private final EnrolmentRecords store;
    private final Consumer<String> outcomeSink;

    public EnrolmentConsumer(RequestQueue<EnrolmentRequest> queue, EnrolmentRecords store,
                             Consumer<String> outcomeSink) {
        this.queue = Objects.requireNonNull(queue);
        this.store = Objects.requireNonNull(store);
        this.outcomeSink = Objects.requireNonNull(outcomeSink);
    }

    @Override public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                EnrolmentRequest request = queue.take();
                if (request == null || request.type() == RequestType.STOP) return;
                var result = store.execute(request);
                String target=request.type()==RequestType.INCREASE_LAB_CAPACITY?" — "+request.preferredLabGroup():"";
                outcomeSink.accept(result.requestId() + ": " + request.moduleCode() + " — " + store.moduleTitle(request.moduleCode()) + target + " — " + result.message());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
