package mes.readerswriters;

/** Locking boundary used by the shared records service. */
public interface StateAccess {
    void lockRead();
    void unlockRead();
    void lockWrite();
    void unlockWrite();
    String strategyName();
}
