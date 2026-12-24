package mes.domain;

/** A lab group such as Lab-1, Lab-2 or Lab-3. */
public record LabGroupId(String value) {
    public LabGroupId {
        if (value == null || !value.matches("Lab-[1-9]\\d*")) throw new IllegalArgumentException("Invalid lab group: " + value);
    }
}
