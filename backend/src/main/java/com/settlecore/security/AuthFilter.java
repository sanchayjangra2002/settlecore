package com.settlecore.security;
import com.settlecore.domain.*; import com.settlecore.repository.*;
import jakarta.servlet.*; import jakarta.servlet.http.*; import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority; import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component; import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException; import java.nio.charset.StandardCharsets; import java.security.MessageDigest; import java.time.Instant; import java.util.*;
/** Accepts either a Bearer JWT (dashboard) or an X-Api-Key header (server-to-server).
 *  API keys are stored only as SHA-256 hashes, like passwords for machines. */
@Component
public class AuthFilter extends OncePerRequestFilter {
  private final JwtService jwt; private final ApiKeyRepository keys; private final MerchantRepository merchants;
  public AuthFilter(JwtService jwt,ApiKeyRepository keys,MerchantRepository merchants){this.jwt=jwt;this.keys=keys;this.merchants=merchants;}
  public static String sha256(String s){
    try{ return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))); }
    catch(Exception e){ throw new IllegalStateException(e); }
  }
  @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws ServletException,IOException {
    try{
      String apiKey=req.getHeader("X-Api-Key");
      if(apiKey!=null&&!apiKey.isBlank()){
        keys.findByKeyHash(sha256(apiKey)).ifPresent(k->merchants.findById(k.merchantId).ifPresent(m->{
          k.lastUsedAt=Instant.now(); keys.save(k);
          authenticate(new AuthPrincipal(m.id,m.email,m.role,m.name,"api_key"));
        }));
      } else {
        String auth=req.getHeader("Authorization");
        if(auth!=null&&auth.startsWith("Bearer ")){
          var c=jwt.parse(auth.substring(7));
          authenticate(new AuthPrincipal(c.getSubject(),c.get("email",String.class),c.get("role",String.class),c.get("name",String.class),"jwt"));
        }
      }
    }catch(Exception ignored){ /* invalid token -> stays unauthenticated, entry point returns 401 JSON */ }
    chain.doFilter(req,res);
  }
  private void authenticate(AuthPrincipal p){
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
      p,null,List.of(new SimpleGrantedAuthority("ROLE_"+p.role().toUpperCase()))));
  }
}
