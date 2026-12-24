package mes.auth;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.SecureRandom;
import java.util.*;

public final class AuthenticationService {
    private final Map<String,UserAccount> accounts=new HashMap<>();
    public AuthenticationService() {
        addAccount("20251202","20251202","Student@iit",Role.STUDENT,null);
        addAccount("leaderL000001","L000001","Leader@iit",Role.MODULE_LEADER,"7SENG007C.1|7BUIS008C.1|7BDIN004C.3");
        addAccount("adminIIT","adminIIT","Admin@iit",Role.REGISTRAR,null);
    }
    public void addAccount(String username,String password,Role role){addAccount(username,username,password,role,null);}
    public void addAccount(String username,String accountId,String password,Role role,String moduleCode){
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
        UserAccount account=new UserAccount(username,accountId,Base64.getEncoder().encodeToString(salt),hash(password,salt),role,moduleCode);
        if(accounts.putIfAbsent(username,account)!=null)throw new IllegalArgumentException("account exists");
    }
    public Optional<UserAccount> login(String username,String password){UserAccount a=accounts.get(username);if(a==null)return Optional.empty();return hash(password,Base64.getDecoder().decode(a.salt())).equals(a.passwordHash())?Optional.of(a):Optional.empty();}
    private static String hash(String password,byte[] salt){try{PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,120000,256);byte[] b=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();spec.clearPassword();return Base64.getEncoder().encodeToString(b);}catch(Exception e){throw new IllegalStateException(e);}}
}
