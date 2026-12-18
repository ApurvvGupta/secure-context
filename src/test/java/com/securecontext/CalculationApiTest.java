package com.securecontext;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_PORT", matches = "[0-9]+")
class CalculationApiTest extends HttpFixture {
    private String calculate(String token, String question) throws Exception {
        var response = request("/api/chat",json.writeValueAsString(Map.of("question",question)),token);
        assertEquals(200,response.statusCode());
        var reply = json.readTree(response.body());
        assertEquals("calculation",reply.get("model").asString());
        return reply.get("answer").asString();
    }

    @Test
    void salesTimeSeries() throws Exception {
        var sales = login("sales");
        String growth = calculate(sales,"What is the year on year growth in revenue?");
        for (String part : new String[]{"25%", "500000", "November 2025", "November 2026"}) {
            assertTrue(growth.contains(part));
        }
        assertEquals(growth,calculate(sales,"Repeat that"));
        assertTrue(calculate(sales,"Year-over-year revenue growth in 2025").contains("20%"));
        assertTrue(calculate(sales,"What is November 2026 month-over-month revenue growth?").contains("4.17%"));
        assertTrue(calculate(sales,"Compare October and November revenue in 2026").contains("100000"));
        assertTrue(calculate(sales,"Average revenue for October and November 2026").contains("2450000"));
        assertTrue(calculate(sales,"Sum of October and November 2026 revenue").contains("4900000"));
        assertTrue(calculate(sales,"Revenue in November 2025").contains("2000000"));
        assertFalse(calculate(sales,"December 2026 revenue").contains("2500000"));
        assertTrue(calculate(sales,"YoY growth for December 2026 revenue").contains("enough accessible data"));
        assertTrue(calculate(sales,"Customer growth YoY").contains("25%"));
    }

    @Test
    void periodFollowUpAndPercentageOf() throws Exception {
        var sales = login("sales");
        assertTrue(calculate(sales,"What is 12.5% of November 2026 revenue?").contains("312500"));
        assertTrue(calculate(sales,"Annual revenue in 2025").contains("24000000"));
        assertTrue(calculate(sales,"What was the YoY growth rate?").contains("20%"));
        assertTrue(calculate(sales,"Monthly revenue growth").contains("4.17%"));
        assertFalse(calculate(sales,"Forecast revenue next month").contains("2500000"));
        var admin = login("admin");
        assertTrue(calculate(admin,"Employee attrition in November 2026").contains("8%"));
        assertTrue(calculate(admin,"Open positions in November 2026").contains("18"));
        assertTrue(calculate(admin,"Warehouse capacity in November 2026").contains("76%"));
        assertTrue(calculate(admin,"Order fulfillment in November 2026").contains("98%"));
    }

    @Test
    void supportDeclineAndRateChange() throws Exception {
        String token = login("support");
        assertTrue(calculate(token,"YoY change in pending tickets").contains("-16%"));
        assertTrue(calculate(token,"Year on year growth").contains("-16%"));
        String answer = calculate(token,"YoY change in resolution rate");
        assertTrue(answer.contains("6 percentage points"));
        assertTrue(answer.contains("6.67%"));
    }

    @Test
    void combinedCalculationsAndPrivacy() throws Exception {
        var admin = login("admin");
        String profit = "Calculate operating profit and profit margin for November 2026";
        var result = calculate(admin,profit);
        assertTrue(result.contains("1300000") && result.contains("52%"));
        assertTrue(calculate(admin,"What percentage of revenue is spent on salaries?").contains("32%"));
        assertTrue(calculate(admin,"Operating expenses as a percentage of revenue").contains("48%"));
        assertTrue(calculate(admin,"What is revenue per employee?").contains("10416.67"));
        assertTrue(calculate(admin,"Revenue minus operating expenses").contains("1300000"));
        assertTrue(calculate(admin,"ratio of revenue to operating expenses").contains("2.08"));
        String sales = login("sales");
        String denied = calculate(sales,profit);
        assertEquals("I don't have enough accessible data for that calculation.",denied);
        assertEquals(denied,calculate(sales,"what percentage of revenue is the salary budget?"));
        assertEquals(denied,calculate(login("support"),"YoY revenue growth"));
        assertEquals(denied,calculate(admin,"November 2024 YoY revenue growth"));
        var mine = request("/api/history",null,sales);
        assertFalse(mine.body().contains("1300000") || mine.body().contains("1200000"));
    }
}
