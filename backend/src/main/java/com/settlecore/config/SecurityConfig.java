package com.settlecore.config;
import com.settlecore.security.AuthFilter;
import org.springframework.context.annotation.*; import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder; import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.*; import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import java.util.List;
@Configuration
public class SecurityConfig {
  @Bean PasswordEncoder passwordEncoder(){ return new BCryptPasswordEncoder(); }
  @Bean CorsConfigurationSource cors(){
    CorsConfiguration c=new CorsConfiguration();
    c.setAllowedOriginPatterns(List.of("*")); c.setAllowedMethods(List.of("GET","POST","PUT","DELETE","OPTIONS"));
    c.setAllowedHeaders(List.of("*")); c.setAllowCredentials(false);
    UrlBasedCorsConfigurationSource s=new UrlBasedCorsConfigurationSource(); s.registerCorsConfiguration("/**",c); return s;
  }
  @Bean SecurityFilterChain chain(HttpSecurity http,AuthFilter authFilter) throws Exception {
    http.csrf(csrf->csrf.disable()).cors(cors->cors.configurationSource(cors()))
      .sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
      .authorizeHttpRequests(a->a
        .requestMatchers(HttpMethod.GET,"/api/health").permitAll()
        .requestMatchers(HttpMethod.POST,"/api/auth/register","/api/auth/login").permitAll()
        .requestMatchers("/api/**").authenticated()
        .anyRequest().permitAll())
      .exceptionHandling(e->e.authenticationEntryPoint((req,res,ex)->{
        res.setStatus(401); res.setContentType("application/json");
        res.getWriter().write("{\"error\":{\"code\":\"unauthorized\",\"message\":\"Login required\"}}");
      }))
      .addFilterBefore(authFilter,UsernamePasswordAuthenticationFilter.class);
    return http.build();
  }
}
