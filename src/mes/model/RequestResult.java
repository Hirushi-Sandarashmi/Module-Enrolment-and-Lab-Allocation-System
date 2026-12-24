package mes.model;

/** Explicit terminal result for each accepted business request. */
public record RequestResult(long requestId, boolean successful, String message) {
    public RequestResult {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message is required");
    }
    public static RequestResult accepted(long id, String message) { return new RequestResult(id, true, message); }
    public static RequestResult rejected(long id, String message) { return new RequestResult(id, false, message); }
}
