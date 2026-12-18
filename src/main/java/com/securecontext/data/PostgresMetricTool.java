package com.securecontext.data;

import com.securecontext.security.UserIdentity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.*;
import java.util.Optional;
import java.util.regex.Pattern;

@Component
public class PostgresMetricTool implements MetricTool {
    private final DatabaseRouter router;

    public PostgresMetricTool(DatabaseRouter router) {
        this.router = router;
    }

    private static final String READ = """
            SELECT record_date, CASE WHEN length(content) <= 64 THEN content END AS amount,
                   count(*) OVER (PARTITION BY date_trunc(CASE WHEN ? THEN 'year' ELSE 'month' END, record_date::timestamp)) AS copies
            FROM business.records
            WHERE department = ? AND record_date IS NOT NULL
              AND (title = ? OR (NOT ? AND title = to_char(record_date, 'FMMonth') || ' ' || ?))
              AND (? = 0 OR extract(year FROM record_date) = ?)
              AND (? = 0 OR extract(month FROM record_date) = ?)
            ORDER BY record_date DESC, id DESC
            LIMIT 1
            """;

    @Override
    public Optional<Reading> read(UserIdentity user, Metric metric, int year, int month, boolean annual) {
        var db = new JdbcTemplate(router.resolve(user));
        db.setQueryTimeout(3);
        String title = annual ? "Annual " + metric.title : metric.title;
        return db.query(READ, rows -> {
            if (!rows.next()) return Optional.empty();
            var date = YearMonth.from(rows.getObject(1, LocalDate.class));
            String text = rows.getString(2);
            if (rows.getInt(3) != 1) return Optional.empty();
            return parse(metric,text).map(value -> new Reading(date, value));
        }, annual, metric.department, title, annual, metric.title, year, year, month, month);
    }

    // Only accept a complete, typed metric. Prose, extra numbers and instructions fail closed.
    static Optional<BigDecimal> parse(Metric metric, String text) {
        if (text == null) return Optional.empty();
        String format = switch (metric.unit) {
            case INR -> "INR\\s+([0-9]{1,12}(?:\\.[0-9]{1,2})?)";
            case PERCENT -> "([0-9]{1,3}(?:\\.[0-9]{1,2})?)%";
            case COUNT -> "([0-9]{1,9})" + switch (metric) {
                case CUSTOMERS -> " new customers";
                case OPENINGS -> " open positions";
                default -> "";
            };
        };
        var matcher = Pattern.compile(format, Pattern.CASE_INSENSITIVE).matcher(text.strip());
        if (!matcher.matches()) return Optional.empty();
        var value = new BigDecimal(matcher.group(1));
        if (metric.unit == Unit.PERCENT && value.compareTo(BigDecimal.valueOf(100)) > 0) return Optional.empty();
        return Optional.of(value);
    }
}
