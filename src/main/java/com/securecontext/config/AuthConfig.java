package com.securecontext.config;

import com.securecontext.security.UserIdentity;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.*;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

import java.nio.charset.StandardCharsets;

@Configuration
public class AuthConfig {
    @Bean
    AuthenticationManager authenticationManager(Environment env) {
        var encoder = new BCryptPasswordEncoder();
        var users = new InMemoryUserDetailsManager();
        for (var identity : UserIdentity.values()) {
            String password = env.getRequiredProperty("APP_" + identity.name() + "_PASSWORD");
            if (password.isBlank() || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalStateException("Invalid seeded password configuration");
            }
            users.createUser(User.withUsername(identity.subject)
                    .password(encoder.encode(password)).roles("CHAT").build());
        }
        var provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }
}
