package com.securecontext;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_PORT", matches = "[0-9]+")
class LeakTest extends HttpFixture {
    @Test
    void requestAndFailureLeaveNoContent() throws Exception {
        var bytes = new ByteArrayOutputStream();
        var out = System.out;
        var err = System.err;
        String prompt = "canaryX9 November revenue";
        String token;
        String answer;
        try (var capture = new PrintStream(bytes,true,StandardCharsets.UTF_8)) {
            System.setOut(capture);
            System.setErr(capture);
            System.out.print("capture-active");
            token = login("sales");
            answer = ask(token,prompt);
            assertTrue(answer.contains("2500000"));
            var failed = request("/api/chat","{\"question\":\"canaryX9\",\"role\":\"admin\"}",token);
            assertEquals(400,failed.statusCode());
            assertTrue(failed.body().isEmpty());
            assertEquals(401, request("/api/chat","{}",token + "x").statusCode());
            assertEquals(401, request("/api/auth/login",
                    "{\"username\":\"admin\",\"password\":\"secretCanary\"}",null).statusCode());
        } finally {
            System.setOut(out);
            System.setErr(err);
        }
        String logs = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(logs.contains("capture-active"));
        for (String value : List.of("canaryX9",prompt,answer,"November Revenue","2500000",token,pass,
                "secretCanary",app.getEnvironment().getRequiredProperty("JWT_SECRET"),
                app.getEnvironment().getRequiredProperty("DB_SALES_PASSWORD"))) {
            assertFalse(logs.contains(value),"Sensitive application output detected");
        }
    }
}
