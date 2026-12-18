package com.securecontext.config;

import com.securecontext.security.UserIdentity;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.Base64;

@Configuration
public class SecurityConfig {
    public static final String ISSUER = "secure-context";
    public static final String AUDIENCE = "chat-api";
    public static final int LIFETIME = 600;

    @Bean
    SecretKey signingKey(Environment env) {
        byte[] bytes = Base64.getDecoder().decode(env.getRequiredProperty("JWT_SECRET"));
        if (bytes.length < 32) throw new IllegalStateException("JWT key too short");
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder encoder(SecretKey key) {
        return NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder decoder(SecretKey key) {
        var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER), this::checkClaims));
        return decoder;
    }

    private OAuth2TokenValidatorResult checkClaims(Jwt jwt) {
        Instant now = Instant.now();
        Instant start = jwt.getIssuedAt();
        Instant end = jwt.getExpiresAt();
        if (UserIdentity.find(jwt.getSubject()).isPresent()
                && jwt.getAudience() != null && jwt.getAudience().contains(AUDIENCE)
                && (jwt.getNotBefore() == null || !jwt.getNotBefore().isAfter(now))
                && start != null && !start.isAfter(now)
                && end != null && end.isAfter(now) && end.isAfter(start)
                && !end.isAfter(start.plusSeconds(LIFETIME))) {
            return OAuth2TokenValidatorResult.success();
        }
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(c -> c.disable())
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(
                        "default-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'")))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/app.js", "/app.css").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint((req, res, ex) -> res.setStatus(401)))
                .build();
    }
}
