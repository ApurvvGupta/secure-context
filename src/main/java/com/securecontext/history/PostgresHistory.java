package com.securecontext.history;

import com.securecontext.data.DatabaseRouter;
import com.securecontext.security.UserIdentity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.sql.*;
import java.util.*;

@Component
public class PostgresHistory implements History {
    private final DatabaseRouter router;
    private final TurnCipher cipher;

    public PostgresHistory(DatabaseRouter router, TurnCipher cipher) {
        this.router = router;
        this.cipher = cipher;
    }

    @Override
    public List<Turn> recent(UserIdentity user) {
        String query = """
                SELECT id, payload FROM chat.turns
                WHERE owner_name = current_user AND created_at > now() - interval '24 hours'
                ORDER BY created_at DESC, id DESC LIMIT 10
                """;
        try (var conn = router.resolve(user).getConnection();
             var stmt = conn.prepareStatement(query);
             var rows = stmt.executeQuery()) {
            var turns = new ArrayList<Turn>();
            while (rows.next()) {
                turns.add(cipher.open(user, rows.getObject(1, UUID.class), rows.getBytes(2)));
            }
            return turns;
        } catch (SQLException e) {
            throw new IllegalStateException("History unavailable");
        }
    }

    @Override
    public void save(UserIdentity user, Turn turn) {
        UUID id = UUID.randomUUID();
        byte[] payload = cipher.seal(user,id,turn);
        try (var conn = router.resolve(user).getConnection()) {
            // Hikari restores the driver flag on close. DB grants still forbid business writes.
            conn.setReadOnly(false);
            try (var stmt = conn.prepareStatement("INSERT INTO chat.turns(id,payload) VALUES (?,?)")) {
                stmt.setObject(1,id);
                stmt.setBytes(2,payload);
                stmt.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("History unavailable");
        }
    }

    @Scheduled(initialDelay = 60000, fixedDelay = 60000)
    public void purgeExpired() {
        boolean failed = false;
        for (UserIdentity user : UserIdentity.values()) {
            try (var conn = router.resolve(user).getConnection()) {
                conn.setReadOnly(false);
                try (var stmt = conn.prepareStatement("""
                        DELETE FROM chat.turns WHERE owner_name = current_user
                        AND created_at <= now() - interval '24 hours'
                        """)) {
                    stmt.executeUpdate();
                }
            } catch (SQLException e) {
                failed = true;
            }
        }
        if (failed) throw new IllegalStateException("Cleanup incomplete");
    }
}
