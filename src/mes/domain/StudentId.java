package mes.domain;

/** Checks that a student ID contains exactly eight digits. */
public final class StudentId {
    private StudentId() { }
    public static String requireValid(String value) {
        if (!isValid(value)) throw new IllegalArgumentException("Student ID must contain exactly 8 digits");
        return value;
    }
    public static boolean isValid(String value) { return value != null && value.matches("\\d{8}"); }
}
