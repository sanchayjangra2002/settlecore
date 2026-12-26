package com.settlecore.security;
import com.settlecore.domain.Merchant; import io.jsonwebtoken.*; import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value; import org.springframework.stereotype.Service;
import javax.crypto.SecretKey; import java.nio.charset.StandardCharsets; import java.util.Date;
@Service
public class JwtService {
  private final SecretKey key;
  public JwtService(@Value("${settlecore.jwt-secret}") String secret){ this.key=Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)); }
  public String issue(Merchant m){
    return Jwts.builder().subject(m.id).claim("email",m.email).claim("role",m.role).claim("name",m.name)
      .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis()+7L*24*3600*1000)).signWith(key).compact();
  }
  public Claims parse(String token){ return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload(); }
}
