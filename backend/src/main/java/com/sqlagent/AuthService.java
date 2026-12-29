package com.sqlagent;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Statement;
import java.time.Instant;
import java.util.*;

@Service
class AuthService {
    record User(long id, String name, String email) {}
    record Login(String token, User user) {}
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final byte[] secret;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);
    private final String dummyHash = encoder.encode("unused-dummy-password");
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final String HEADER = B64.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    AuthService(JdbcTemplate db, ObjectMapper json, @Value("${sqlagent.jwt.secret}") String secret) {
        if (secret.length() < 32 || secret.startsWith("replace_")) throw new IllegalStateException("Run setup to generate JWT_SECRET.");
        this.db = db; this.json = json; this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }
    Login register(String rawName, String rawEmail, String password) {
        String name = rawName == null ? "" : rawName.strip();
        String email = normalize(rawEmail);
        if (name.isBlank() || name.length() > 100 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") || email.length()>190)
            throw new ApiException(400,"Enter a valid name and email.");
        if (password == null || password.length()<8 || password.getBytes(StandardCharsets.UTF_8).length>72)
            throw new ApiException(400,"Password must contain 8–72 UTF-8 bytes.");
        String hash = encoder.encode(password);
        var key = new GeneratedKeyHolder();
        try {
            db.update(c -> {
                var p = c.prepareStatement("INSERT INTO users(name,email,password_hash) VALUES(?,?,?)", Statement.RETURN_GENERATED_KEYS);
                p.setString(1,name); p.setString(2,email); p.setString(3,hash); return p;
            }, key);
        } catch (DuplicateKeyException e) { throw new ApiException(409,"An account with that email already exists."); }
        User u = new User(Objects.requireNonNull(key.getKey()).longValue(),name,email);
        return new Login(issue(u.id),u);
    }
    Login login(String email, String password) {
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length>72 || email==null || email.length()>190) throw invalidLogin();
        var users = db.query("SELECT id,name,email,password_hash FROM users WHERE email=?", (r,i)->Map.of(
            "id",r.getLong(1),"name",r.getString(2),"email",r.getString(3),"hash",r.getString(4)), normalize(email));
        var u = users.isEmpty()?null:users.getFirst();
        if (!encoder.matches(password, u==null?dummyHash:(String)u.get("hash")) || u==null) throw invalidLogin();
        User user = new User((Long)u.get("id"),(String)u.get("name"),(String)u.get("email"));
        return new Login(issue(user.id),user);
    }
    private ApiException invalidLogin() { return new ApiException(401,"Invalid email or password."); }
    private String normalize(String s) { return s==null?"":s.strip().toLowerCase(Locale.ROOT); }
    private byte[] sign(String value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret,"HmacSHA256"));
        return mac.doFinal(value.getBytes(StandardCharsets.US_ASCII));
    }
    private String issue(long id) {
        try {
            String body=B64.encodeToString(json.writeValueAsBytes(Map.of("sub",Long.toString(id),"exp",Instant.now().plusSeconds(8*3600).getEpochSecond())));
            String unsigned=HEADER+"."+body;
            return unsigned+"."+B64.encodeToString(sign(unsigned));
        } catch(Exception e) { throw new IllegalStateException("Token creation failed."); }
    }
    long require(String auth) {
        try {
            if (auth==null || !auth.startsWith("Bearer ") || auth.length()>2048) throw new Exception();
            String[] parts=auth.substring(7).split("\\.",-1);
            if(parts.length!=3 || !parts[0].equals(HEADER) || !MessageDigest.isEqual(sign(parts[0]+"."+parts[1]),Base64.getUrlDecoder().decode(parts[2]))) throw new Exception();
            var payload=json.readTree(Base64.getUrlDecoder().decode(parts[1]));
            if(payload.path("exp").asLong() <= Instant.now().getEpochSecond()) throw new Exception();
            long id=Long.parseLong(payload.path("sub").asText());
            if(id<=0) throw new Exception();
            return id;
        } catch(Exception e) { throw new ApiException(401,"Your session has expired. Sign in again."); }
    }
    User user(long id) {
        var list=db.query("SELECT id,name,email FROM users WHERE id=?", (r,i)->new User(r.getLong(1),r.getString(2),r.getString(3)),id);
        if(list.isEmpty()) throw new ApiException(401,"Account not found.");
        return list.getFirst();
    }
}
