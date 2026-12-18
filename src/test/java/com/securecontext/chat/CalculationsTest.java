package com.securecontext.chat;

import com.securecontext.data.MetricTool.*;
import com.securecontext.security.UserIdentity;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.*;

import static com.securecontext.data.MetricTool.Metric.*;
import static org.junit.jupiter.api.Assertions.*;

class CalculationsTest {
    private final List<Metric> requested = new ArrayList<>();
    private final Calculations calculator = new Calculations((user, metric, year, month, annual) -> {
        assertEquals(UserIdentity.SALES, user);
        requested.add(metric);
        if (metric != REVENUE) return Optional.empty();
        if (year == 2023) return Optional.empty();
        int value = year == 2024 ? 0 : year == 2025 ? 3 : 4;
        return Optional.of(new Reading(YearMonth.of(year == 0 ? 2026 : year,annual ? 12 : 11),BigDecimal.valueOf(value)));
    });

    private String ask(String text) {
        return calculator.answer(UserIdentity.SALES,text).orElseThrow();
    }

    @Test
    void exactArithmeticAndZeroBase() {
        assertTrue(ask("What is the year-on-year growth in revenue for November 2026?").contains("33.33%"));
        assertEquals(List.of(REVENUE,REVENUE),requested);
        assertTrue(ask("2025 annual revenue growth").contains("undefined"));
        assertEquals(Calculations.MISSING,ask("2024 annual revenue growth"));
    }

    @Test
    void incompleteOrAmbiguousRequests() {
        assertEquals(Calculations.MISSING,ask("calculate operating profit"));
        assertEquals(List.of(REVENUE,EXPENSES),requested);
        requested.clear();
        assertEquals(Calculations.CLARIFY,ask("YoY growth in product usage"));
        assertTrue(ask("predict revenue for next year").contains("unavailable"));
        assertTrue(calculator.answer(UserIdentity.SALES,"What is customer growth?").isEmpty());
        assertTrue(requested.isEmpty());
    }
}
