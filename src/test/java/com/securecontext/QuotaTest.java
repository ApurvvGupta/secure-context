package com.securecontext;

import com.securecontext.data.DatabaseRouter;
import com.securecontext.security.UserIdentity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_PORT", matches = "[0-9]+")
class QuotaTest extends HttpFixture {
    @Test
    void concurrentPerLoginLimitAndReset() throws Exception {
        String sales = login("sales"), support = login("support");
        var pool = app.getBean(DatabaseRouter.class).resolve(UserIdentity.SALES);
        try (var conn = pool.getConnection(); var sql = conn.createStatement()) {
            conn.setReadOnly(false);
            assertEquals(0,sql.executeUpdate("UPDATE chat.quota SET requests=0 WHERE owner_name='support_user'"));
            assertEquals(1,sql.executeUpdate("UPDATE chat.quota SET started_at=now(),requests=59"));
            try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                Callable<Integer> call = () -> request("/api/history",null,sales).statusCode();
                var results = executor.invokeAll(List.of(call,call,call));
                var codes = new ArrayList<Integer>();
                for (var result : results) codes.add(result.get());
                Collections.sort(codes);
                assertEquals(List.of(200,429,429),codes);
                assertEquals(429,request("/api/chat","{\"question\":\"revenue\"}",login("sales")).statusCode());
                assertEquals(200,request("/api/history",null,support).statusCode());
            } finally {
                sql.executeUpdate("UPDATE chat.quota SET started_at=now()-interval '61 seconds'");
            }
            assertEquals(200,request("/api/history",null,sales).statusCode());
        }
    }
}
