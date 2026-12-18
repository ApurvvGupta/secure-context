package com.securecontext;

import com.securecontext.history.*;
import com.securecontext.data.DatabaseRouter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.sql.*;
import java.util.*;
import static com.securecontext.security.UserIdentity.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_PORT", matches = "[0-9]+")
class HistoryTest extends HttpFixture {
    @Test
    void onlyOwnTurnsAndFollowups() throws Exception {
        var a = login("sales");
        var b = login("support");
        var admin = login("admin");
        ask(a,"alphaMarker November revenue for demo@example.test");
        ask(b,"betaMarker pending tickets");
        assertTrue(ask(a,"Repeat that").contains("2500000"));
        assertTrue(ask(b,"Repeat that").contains("42"));
        String mine = request("/api/history",null,a).body();
        assertTrue(mine.contains("alphaMarker") && mine.contains("[email]"));
        assertFalse(mine.contains("example.test") || mine.contains("betaMarker"));
        String theirs = request("/api/history?user=sales",null,b).body();
        assertTrue(theirs.contains("betaMarker"));
        assertFalse(theirs.contains("alphaMarker"));
        String other = request("/api/history",null,admin).body();
        assertFalse(other.contains("alphaMarker") || other.contains("betaMarker"));
        assertEquals(401, request("/api/history",null,null).statusCode());
        for (var item : json.readTree(mine)) {
            assertEquals(2,item.size());
            assertTrue(item.has("question") && item.has("answer"));
        }
    }

    @Test
    void cryptoBinding() {
        var cipher = app.getBean(TurnCipher.class);
        var turn = new History.Turn("private question","private answer");
        var id = UUID.randomUUID();
        var bytes = cipher.seal(SALES,id,turn);
        assertEquals(turn,cipher.open(SALES,id,bytes));
        assertFalse(Arrays.equals(bytes,cipher.seal(SALES,id,turn)));
        assertThrows(IllegalStateException.class, () -> cipher.open(SUPPORT,id,bytes));
        assertThrows(IllegalStateException.class, () -> cipher.open(SALES,UUID.randomUUID(),bytes));
        bytes[15] ^= 1;
        assertThrows(IllegalStateException.class, () -> cipher.open(SALES,id,bytes));
    }

    @Test
    void rawDatabaseIsolationAndPurge() throws Exception {
        var history = app.getBean(PostgresHistory.class);
        var router = app.getBean(DatabaseRouter.class);
        history.save(SALES, new History.Turn("uniqueSecret","uniqueAnswer"));
        assertEquals("uniqueSecret",history.recent(SALES).getFirst().question());
        try (var conn = router.resolve(SALES).getConnection(); var sql = conn.createStatement()) {
            assertTrue(conn.isReadOnly());
            conn.setReadOnly(false);
            try (var rows = sql.executeQuery("SELECT payload FROM chat.turns")) {
                assertTrue(rows.next());
                do {
                    String bytes = new String(rows.getBytes(1),java.nio.charset.StandardCharsets.ISO_8859_1);
                    assertFalse(bytes.contains("uniqueSecret") || bytes.contains("uniqueAnswer"));
                } while (rows.next());
            }
            assertEquals("42501",assertThrows(SQLException.class, () ->
                    sql.execute("INSERT INTO chat.turns(owner_name) VALUES ('support_user')")).getSQLState());
            assertEquals(0,sql.executeUpdate("DELETE FROM chat.turns WHERE created_at > now()-interval '24 hours'"));
            String expired = "SELECT id FROM chat.turns WHERE created_at <= now()-interval '24 hours'";
            try (var rows = sql.executeQuery(expired)) { assertTrue(rows.next()); }
            history.purgeExpired();
            try (var rows = sql.executeQuery(expired)) { assertFalse(rows.next()); }
            assertEquals("uniqueSecret",history.recent(SALES).getFirst().question());
        }
        for (var user : List.of(SUPPORT,ADMIN)) {
            try (var conn = router.resolve(user).getConnection(); var sql = conn.createStatement();
                 var rows = sql.executeQuery("SELECT id FROM chat.turns WHERE owner_name='sales_user'")) {
                assertFalse(rows.next());
            }
        }
    }
}
