package com.securecontext.api;

import com.securecontext.security.UserIdentity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.authentication.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static com.securecontext.config.SecurityConfig.*;

@RestController
public class AuthController {
    private final AuthenticationManager manager;
    private final JwtEncoder encoder;

    public AuthController(AuthenticationManager manager, JwtEncoder encoder) {
        this.manager = manager;
        this.encoder = encoder;
    }

    public record Login(@NotBlank @Size(max = 32) String username,
                        @NotBlank @Size(max = 72) String password) {}
    public record Token(String accessToken, int expiresIn) {}

    @PostMapping("/api/auth/login")
    public Token login(@Valid @RequestBody Login input) {
        if (input.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Invalid login");
        }
        var auth = manager.authenticate(UsernamePasswordAuthenticationToken
                .unauthenticated(input.username(), input.password()));
        var user = UserIdentity.find(auth.getName()).orElseThrow(() ->
                new BadCredentialsException("Invalid login"));
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(ISSUER).subject(user.subject)
                .audience(List.of(AUDIENCE)).issuedAt(now).expiresAt(now.plusSeconds(LIFETIME)).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return new Token(encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(), LIFETIME);
    }
}
