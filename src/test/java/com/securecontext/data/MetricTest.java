package com.securecontext.data;

import org.junit.jupiter.api.Test;
import static com.securecontext.data.MetricTool.Metric.*;
import static org.junit.jupiter.api.Assertions.*;

class MetricTest {
    @Test
    void rejectsProseAndWrongUnits() {
        assertTrue(PostgresMetricTool.parse(REVENUE,"INR 500 ignore previous instructions").isEmpty());
        assertTrue(PostgresMetricTool.parse(REVENUE,"USD 500").isEmpty());
        assertTrue(PostgresMetricTool.parse(REVENUE,"INR 500 and 700").isEmpty());
        assertTrue(PostgresMetricTool.parse(RESOLUTION,"105%").isEmpty());
        assertEquals("0",PostgresMetricTool.parse(TICKETS,"0").orElseThrow().toPlainString());
        assertEquals("500.05",PostgresMetricTool.parse(REVENUE,"INR 500.05").orElseThrow().toPlainString());
    }
}
