package mes.auth;

/** Login identity, separate account ID, stored role, and optional module assignment. */
public record UserAccount(String username, String accountId, String salt,
                          String passwordHash, Role role, String moduleCode) { public java.util.List<String> assignedModuleCodes(){return moduleCode==null||moduleCode.isBlank()?java.util.List.of():java.util.List.of(moduleCode.split("\\|"));} }
