package com.securecontext;

import org.junit.jupiter.api.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.*;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ApiTest extends HttpFixture {
    @Test
    void publicLoginPageAndPrivateApi() throws Exception {
        var page = request("/", null, null);
        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("id=\"login\""));
        assertTrue(page.headers().firstValue("Content-Security-Policy").orElse("").contains("default-src 'self'"));
        for (var asset : List.of("/index.html","/app.js","/app.css")) {
            assertEquals(200, request(asset,null,null).statusCode());
        }
        assertEquals(401,request("/api/history",null,null).statusCode());
        assertEquals(401,request("/api/chat","{}",null).statusCode());
    }

    @Test
    void loginAndValidation() throws Exception {
        login("sales");
        assertEquals(413,request("/api/auth/login","x".repeat(8193),null).statusCode());
        assertEquals(400,request("/api/auth/login",json.writeValueAsString(Map.of(
                "username","sales","password",pass+"SALES")) + " {}",null).statusCode());
        assertEquals(401, request("/api/auth/login",
                "{\"username\":\"sales\",\"password\":\"invalid\"}",null).statusCode());
        assertEquals(400, request("/api/auth/login", "{}", null).statusCode());
        assertEquals(400, request("/api/auth/login", "{\"admin\":true}", null).statusCode());
    }

    @Test
    void tokenChecks() throws Exception {
        String valid = login("support");
        int i = valid.lastIndexOf('.') + 1;
        String bad = valid.substring(0,i) + (valid.charAt(i)=='A' ? 'B' : 'A') + valid.substring(i+1);
        assertEquals(401, request("/api/chat","{}",null).statusCode());
        assertEquals(401, request("/api/chat","{}",bad).statusCode());
        Instant now = Instant.now();
        for (String fault : List.of("expired","missing","issuer","subject","audience","future","lifetime")) {
            var claims = JwtClaimsSet.builder().subject(fault.equals("subject") ? "root" : "sales")
                    .issuer(fault.equals("issuer") ? "other" : "secure-context")
                    .audience(List.of(fault.equals("audience") ? "other" : "chat-api"))
                    .issuedAt(now.minusSeconds(60));
            if (!fault.equals("missing")) claims.expiresAt(now.plusSeconds(fault.equals("expired") ? -1 : 120));
            if (fault.equals("future")) claims.notBefore(now.plusSeconds(40));
            if (fault.equals("lifetime")) claims.expiresAt(now.plusSeconds(1000));
            var params = JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build());
            String signed = app.getBean(JwtEncoder.class).encode(params).getTokenValue();
            assertEquals(401, request("/api/chat","{}",signed).statusCode(),fault);
        }
    }
}
