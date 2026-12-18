package com.securecontext.model;

import com.securecontext.data.BusinessTool.Fact;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class ModelTest {
    final ModelClient.Input input = new ModelClient.Input("revenue?", List.of(
            new Fact("Revenue", "INR 100 source-only marker")));

    @Test
    void mockSummarizes() {
        assertEquals("Revenue was INR 100.", new MockModel().infer(input));
    }

    @Test
    void localContractAndTimeout() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var sent = new AtomicReference<String>();
        server.createContext("/api/chat", exchange -> {
            try (exchange) {
                sent.set(new String(exchange.getRequestBody().readAllBytes()));
                byte[] reply = "{\"message\":{\"content\":\"local response\"}}".getBytes();
                exchange.sendResponseHeaders(200, reply.length);
                exchange.getResponseBody().write(reply);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            assertEquals("local response",new OllamaModel(port, Duration.ofSeconds(3)).infer(input));
            var body = new JsonMapper().readTree(sent.get());
            assertFalse(body.has("tools"));
            var messages = body.get("messages");
            assertEquals("system",messages.get(0).get("role").asString());
            assertFalse(messages.get(0).get("content").asString().contains("source-only"));
            assertTrue(messages.get(1).get("content").asString().contains("source-only"));
            server.removeContext("/api/chat");
            var client = new OllamaModel(port,Duration.ofSeconds(2));
            assertThrows(IllegalStateException.class, () -> client.infer(input));
            server.createContext("/api/chat", exchange -> {
                try (exchange) { Thread.sleep(300); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            });
            var slow = new OllamaModel(port,Duration.ofMillis(60));
            assertThrows(IllegalStateException.class, () -> slow.infer(input));
        } finally {
            server.stop(0);
        }
    }
}
