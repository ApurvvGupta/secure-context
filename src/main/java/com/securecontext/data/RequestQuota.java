package com.securecontext.data;

import com.securecontext.security.UserIdentity;
import org.springframework.stereotype.Component;
import java.sql.SQLException;

@Component
public class RequestQuota {
    private final DatabaseRouter router;

    public RequestQuota(DatabaseRouter router) {
        this.router = router;
    }

    public void charge(UserIdentity user) {
        // Concurrent updates serialize on this user's row. The database supplies time.
        String query = """
                UPDATE chat.quota SET
                    requests = CASE WHEN started_at <= now() - interval '1 minute'
                                    THEN 1 ELSE requests + 1 END,
                    started_at = CASE WHEN started_at <= now() - interval '1 minute'
                                      THEN now() ELSE started_at END
                WHERE owner_name = current_user
                  AND (started_at <= now() - interval '1 minute' OR requests < 60)
                """;
        try (var conn = router.resolve(user).getConnection()) {
            conn.setReadOnly(false);
            try (var stmt = conn.prepareStatement(query)) {
                if (stmt.executeUpdate() != 1) throw new LimitReached();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Quota unavailable");
        }
    }

    public static class LimitReached extends RuntimeException {}
}
