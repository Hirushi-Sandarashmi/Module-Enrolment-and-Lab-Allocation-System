package mes.domain;

/** A unique module code with at least eight letters, digits or common separators. */
public record ModuleCode(String value) {
    public ModuleCode {
        if (value == null || !value.matches("[A-Za-z0-9][A-Za-z0-9._-]{7,}"))
            throw new IllegalArgumentException("Module code must be at least 8 characters and use only letters, numbers, dots, hyphens or underscores");
    }
}
