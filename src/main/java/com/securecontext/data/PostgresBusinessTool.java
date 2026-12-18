package com.securecontext.data;

import com.securecontext.security.UserIdentity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import java.util.List;

@Component
public class PostgresBusinessTool implements BusinessTool {
    // Match stems in titles only. Explicit department terms narrow relevance, never grant access.
    private static final String SEARCH = """
            WITH terms AS (
                SELECT tsvector_to_array(to_tsvector('english', ?)) AS words,
                       regexp_split_to_array(lower(?), '[^a-z]+') AS tokens
            ), latest AS (
                SELECT department, title, left(content, 512) AS excerpt, record_date, id,
                       row_number() OVER (
                           PARTITION BY department, regexp_replace(title, '^' || to_char(record_date,'FMMonth') || ' ', '')
                           ORDER BY record_date DESC, id DESC
                       ) AS position
                FROM business.records
                WHERE title NOT LIKE 'Annual %'
            )
            SELECT r.title, r.excerpt
            FROM latest r CROSS JOIN terms
            CROSS JOIN LATERAL (
                SELECT count(*) AS score
                FROM unnest(tsvector_to_array(to_tsvector('english', r.title))) word
                WHERE word = ANY(terms.words)
            ) rank
            WHERE r.position = 1 AND score > 0 AND
                (NOT (terms.tokens && ARRAY['sales','support','hr','finance','operations'])
                 OR lower(r.department) = ANY(terms.tokens))
            ORDER BY score DESC, r.record_date DESC, r.id DESC
            LIMIT 3
            """;

    private final DatabaseRouter router;

    public PostgresBusinessTool(DatabaseRouter router) {
        this.router = router;
    }

    @Override
    public List<Fact> search(UserIdentity user, String question) {
        var jdbc = new JdbcTemplate(router.resolve(user));
        jdbc.setQueryTimeout(3);
        return jdbc.query(SEARCH, (row, index) ->
                new Fact(row.getString("title"), row.getString("excerpt")), question, question);
    }
}
