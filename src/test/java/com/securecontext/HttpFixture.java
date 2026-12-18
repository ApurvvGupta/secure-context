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

abstract class HttpFixture {
    static ConfigurableApplicationContext app;
    static String base;
    static final HttpClient client = HttpClient.newHttpClient();
    static final JsonMapper json = new JsonMapper();
    static final String pass = UUID.randomUUID().toString();

    @BeforeAll
    static void start() throws Exception {
        var spring = new SpringApplication(Main.class);
        Map<String,Object> config = new HashMap<>();
        config.put("server.port", "0");
        config.put("chat.model", "mock");
        for (String name : List.of("SALES","SUPPORT","ADMIN")) {
            config.put("APP_" + name + "_PASSWORD", pass + name);
            config.put("DB_" + name + "_PASSWORD", System.getenv().getOrDefault(
                    "TEST_" + name + "_PASSWORD", UUID.randomUUID().toString()));
        }
        config.put("HISTORY_KEY", Base64.getEncoder().encodeToString(
                java.security.MessageDigest.getInstance("SHA-256").digest(pass.getBytes())));
        config.put("JWT_SECRET", Base64.getEncoder().encodeToString(pass.getBytes()));
        config.put("DB_PORT", System.getenv().getOrDefault("TEST_DB_PORT","1"));
        spring.addInitializers(ctx -> ctx.getEnvironment().getPropertySources().addFirst(
                new org.springframework.core.env.MapPropertySource("testOnly", config)));
        app = spring.run();
        base = "http://127.0.0.1:" + ((WebServerApplicationContext) app).getWebServer().getPort();
    }

    @AfterAll
    static void stop() {
        if (app != null) app.close();
    }

    static HttpResponse<String> request(String path, String body, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + path));
        if (body != null) request.header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    static String login(String name) throws Exception {
        var result = request("/api/auth/login", json.writeValueAsString(Map.of(
                "username", name, "password", pass + name.toUpperCase(Locale.ROOT))), null);
        assertEquals(200, result.statusCode());
        assertTrue(result.headers().firstValue("set-cookie").isEmpty());
        String token = json.readTree(result.body()).get("accessToken").asString();
        assertEquals(name, app.getBean(JwtDecoder.class).decode(token).getSubject());
        return token;
    }


    static String ask(String token, String question) throws Exception {
        var response = request("/api/chat", json.writeValueAsString(Map.of("question",question)), token);
        assertEquals(200,response.statusCode());
        var reply = json.readTree(response.body());
        assertTrue(Set.of("mock","calculation").contains(reply.get("model").asString()));
        return reply.get("answer").asString();
    }
}
