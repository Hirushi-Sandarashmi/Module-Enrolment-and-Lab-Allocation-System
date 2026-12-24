package mes.model;

import java.util.Objects;

/** Immutable command submitted by a producer for a module. */
public record EnrolmentRequest(long requestId, RequestType type, String studentId,
                               String moduleCode, String preferredLabGroup, int capacityDelta) {
    public EnrolmentRequest(long requestId, RequestType type, String studentId,
                            String moduleCode, String preferredLabGroup) {
        this(requestId, type, studentId, moduleCode, preferredLabGroup, 0);
    }
    public EnrolmentRequest {
        Objects.requireNonNull(type, "type");
        if (type != RequestType.STOP) {
            if (requestId < 0) throw new IllegalArgumentException("requestId must be non-negative");
            Objects.requireNonNull(moduleCode, "moduleCode");
            if (moduleCode.isBlank()) throw new IllegalArgumentException("moduleCode must not be blank");
            if ((type == RequestType.ENROL || type == RequestType.WITHDRAW) && studentId == null)
                throw new IllegalArgumentException("studentId is required");
            if (type == RequestType.INCREASE_CAPACITY && capacityDelta < 1)
                throw new IllegalArgumentException("capacity increase must be positive");
            if (type == RequestType.INCREASE_LAB_CAPACITY && (capacityDelta < 1 || preferredLabGroup == null || preferredLabGroup.isBlank()))
                throw new IllegalArgumentException("lab capacity increase needs a lab group and a positive seat count");
        }
    }
    public static EnrolmentRequest stopSignal() { return new EnrolmentRequest(-1, RequestType.STOP, null, null, null, 0); }
}
